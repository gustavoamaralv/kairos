package br.com.kairos.account;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:kairos_kr018;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
class RegistrationAndIsolationHttpTest {
    private static final String EMAIL_PASSWORD = "Senha-Ficticia-2026!";
    private static final String LEGACY_PASSWORD = "Senha legada fictícia com 28";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate database;

    @Autowired
    ObjectMapper json;

    @Autowired
    AccountService accounts;

    @Autowired
    SimulatedMailSender mailSender;

    @Autowired
    ControllableClock clock;

    @BeforeEach
    void resetMocks() {
        mailSender.reset();
        clock.reset();
    }

    @Test
    void telaInicialExibeLoginCadastroEConfirmacao() throws Exception {
        Browser guest = new Browser();
        var home = guest.get("/");
        assertThat(home.statusCode()).isEqualTo(200);
        assertThat(home.body()).contains(
                "id=\"auth-mode-login\"",
                "id=\"auth-mode-register\"",
                "id=\"auth-mode-verify\"",
                "id=\"login-form\"",
                "id=\"register-form\"",
                "id=\"verify-form\"",
                "E-mail ou usuário");
    }

    @Test
    void cadastroExigeVerificacaoPorCodigoUsoUnicoECooldownDeReenvio() throws Exception {
        Browser guest = new Browser();
        Token csrf = guest.token();

        // Sem CSRF é bloqueado com 403
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"nova.conta@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                null, Browser.JSON).statusCode()).isEqualTo(403);

        // Cadastro normaliza e-mail, grava hash do código (nunca texto puro) e mantém conta inativa
        var registered = guest.send("POST", "/api/auth/register",
                "{\"email\":\"  Nova.Conta@Kairos.Test  \",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON);
        assertThat(registered.statusCode()).isEqualTo(201);
        JsonNode regBody = read(registered);
        assertThat(regBody.path("email").asString()).isEqualTo("nova.conta@kairos.test");
        assertThat(regBody.path("verificationRequired").asBoolean()).isTrue();
        assertThat(guest.get("/api/auth/session").statusCode()).isEqualTo(401);

        assertThat(mailSender.sent()).hasSize(1);
        String initialCode = mailSender.lastCodeFor("nova.conta@kairos.test");
        assertThat(initialCode).matches("\\d{6}");

        String storedCodeHash = database.queryForObject(
                "SELECT verification_code_hash FROM kairos_user WHERE email = ?",
                String.class, "nova.conta@kairos.test");
        Boolean verifiedBefore = database.queryForObject(
                "SELECT email_verified FROM kairos_user WHERE email = ?",
                Boolean.class, "nova.conta@kairos.test");
        assertThat(verifiedBefore).isFalse();
        assertThat(storedCodeHash).startsWith("$2a$12$").isNotEqualTo(initialCode);

        // Conta não verificada não autentica nem acessa API protegida
        assertThat(guest.login("nova.conta@kairos.test", EMAIL_PASSWORD, csrf).statusCode()).isEqualTo(401);
        assertThat(guest.get("/api/tasks").statusCode()).isEqualTo(401);

        // Cadastro duplicado enquanto pendente retorna 409
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"nova.conta@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(409);

        // Reenvio antes de 60s respeita cooldown e mantém código original
        assertThat(guest.send("POST", "/api/auth/resend-verification",
                "{\"email\":\"nova.conta@kairos.test\"}", csrf, Browser.JSON).statusCode()).isEqualTo(202);
        assertThat(mailSender.sent()).hasSize(1);

        // Após 61s, reenvio emite novo código e invalida o código anterior
        clock.advance(Duration.ofSeconds(61));
        assertThat(guest.send("POST", "/api/auth/resend-verification",
                "{\"email\":\"  NOVA.CONTA@kairos.test \"}", csrf, Browser.JSON).statusCode()).isEqualTo(202);
        assertThat(mailSender.sent()).hasSize(2);
        String renewedCode = mailSender.lastCodeFor("nova.conta@kairos.test");

        if (!renewedCode.equals(initialCode)) {
            assertThat(guest.send("POST", "/api/auth/verify-email",
                    "{\"email\":\"nova.conta@kairos.test\",\"code\":\"" + initialCode + "\"}",
                    csrf, Browser.JSON).statusCode()).isEqualTo(400);
        }

        // Confirmação com o código válido ativa a conta
        assertThat(guest.send("POST", "/api/auth/verify-email",
                "{\"email\":\"  Nova.Conta@Kairos.Test \",\"code\":\"" + renewedCode + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(204);

        // Uso único: reutilizar o mesmo código falha com 400
        assertThat(guest.send("POST", "/api/auth/verify-email",
                "{\"email\":\"nova.conta@kairos.test\",\"code\":\"" + renewedCode + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(400);

        // E-mail já verificado rejeita novo cadastro com 409
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"nova.conta@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(409);

        // Login por e-mail funciona e logout encerra sessão
        assertThat(guest.login("  Nova.Conta@Kairos.Test ", EMAIL_PASSWORD, csrf).statusCode()).isEqualTo(204);
        assertThat(read(guest.get("/api/auth/session")).path("username").asString())
                .isEqualTo("nova.conta@kairos.test");
        assertThat(guest.send("POST", "/api/auth/logout", "", guest.token(), Browser.FORM).statusCode())
                .isEqualTo(204);
        assertThat(guest.get("/api/auth/session").statusCode()).isEqualTo(401);
    }

    @Test
    void impoeLimiteDeCincoTentativasEValidadeDeDezMinutosNoCodigo() throws Exception {
        Browser guest = new Browser();
        Token csrf = guest.token();

        // 1) Bloqueio após 5 tentativas incorretas
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"tentativas@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(201);
        String realCode = mailSender.lastCodeFor("tentativas@kairos.test");
        String wrongCode = "000000".equals(realCode) ? "999999" : "000000";

        for (int i = 0; i < 5; i++) {
            assertThat(guest.send("POST", "/api/auth/verify-email",
                    "{\"email\":\"tentativas@kairos.test\",\"code\":\"" + wrongCode + "\"}",
                    csrf, Browser.JSON).statusCode()).isEqualTo(400);
        }
        // Mesmo informando o código verdadeiro na 6ª tentativa, ele já foi invalidado
        assertThat(guest.send("POST", "/api/auth/verify-email",
                "{\"email\":\"tentativas@kairos.test\",\"code\":\"" + realCode + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(400);
        assertThat(guest.login("tentativas@kairos.test", EMAIL_PASSWORD, csrf).statusCode()).isEqualTo(401);

        // 2) Expiração após 10 minutos
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"expirado@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(201);
        String expiringCode = mailSender.lastCodeFor("expirado@kairos.test");
        clock.advance(Duration.ofMinutes(10).plusSeconds(1));

        assertThat(guest.send("POST", "/api/auth/verify-email",
                "{\"email\":\"expirado@kairos.test\",\"code\":\"" + expiringCode + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(400);
        Integer attempts = database.queryForObject(
                "SELECT verification_attempts FROM kairos_user WHERE email = ?",
                Integer.class, "expirado@kairos.test");
        assertThat(attempts).isZero();
        assertThat(guest.login("expirado@kairos.test", EMAIL_PASSWORD, csrf).statusCode()).isEqualTo(401);

        // 3) Falha no envio SMTP reverte transação sem deixar conta órfã
        mailSender.failNext(true);
        assertThat(guest.send("POST", "/api/auth/register",
                "{\"email\":\"falha.smtp@kairos.test\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(503);
        Integer countOrphan = database.queryForObject(
                "SELECT COUNT(*) FROM kairos_user WHERE email = ?",
                Integer.class, "falha.smtp@kairos.test");
        assertThat(countOrphan).isZero();
    }

    @Test
    void isolaIntegralmenteDuasContasDeEmailEPreservaContaLegada() throws Exception {
        // Conta legada (sem e-mail) continua autenticando e preservando seus registros
        accounts.provision("legado.kr018", LEGACY_PASSWORD);
        Browser legacy = new Browser();
        assertThat(legacy.login("legado.kr018", LEGACY_PASSWORD, legacy.token()).statusCode()).isEqualTo(204);
        var legacyTask = legacy.send("POST", "/api/tasks",
                "{\"title\":\"Tarefa da conta legada\"}", legacy.token(), Browser.JSON);
        assertThat(legacyTask.statusCode()).isEqualTo(201);
        long legacyTaskId = read(legacyTask).path("id").asLong();

        // Duas contas novas criadas e verificadas por e-mail
        Browser userA = registerVerifyAndLogin("isolamento.alfa@kairos.test");
        Browser userB = registerVerifyAndLogin("isolamento.beta@kairos.test");

        Token tokenA = userA.token();
        Token tokenB = userB.token();

        var taskA = userA.send("POST", "/api/tasks",
                "{\"title\":\"Planejamento Alfa\",\"scheduledDate\":\"2026-12-22\",\"scheduledTime\":\"09:00\",\"durationMinutes\":30}",
                tokenA, Browser.JSON);
        assertThat(taskA.statusCode()).isEqualTo(201);
        long taskAId = read(taskA).path("id").asLong();

        var habitA = userA.send("POST", "/api/habits", """
                {"name":"Leitura Alfa","startDate":"2026-12-20","frequency":"DAILY","weekdays":[],"scheduledTime":"07:00","durationMinutes":20}
                """, tokenA, Browser.JSON);
        assertThat(habitA.statusCode()).isEqualTo(201);
        long habitAId = read(habitA).path("id").asLong();

        var taskB = userB.send("POST", "/api/tasks",
                "{\"title\":\"Revisão Beta\",\"scheduledDate\":\"2026-12-22\"}",
                tokenB, Browser.JSON);
        assertThat(taskB.statusCode()).isEqualTo(201);
        long taskBId = read(taskB).path("id").asLong();

        // Conta A vê apenas seus dados
        assertThat(strings(read(userA.get("/api/tasks")), "title"))
                .containsExactly("Planejamento Alfa");
        assertThat(strings(read(userA.get("/api/habits")), "name"))
                .containsExactly("Leitura Alfa");
        assertThat(userA.get("/api/tasks/" + taskBId).statusCode()).isEqualTo(404);
        assertThat(userA.get("/api/tasks/" + legacyTaskId).statusCode()).isEqualTo(404);

        // Conta B vê apenas seus dados e recebe 404 ao tentar acessar ou alterar registros de A ou da conta legada
        assertThat(strings(read(userB.get("/api/tasks")), "title"))
                .containsExactly("Revisão Beta");
        assertThat(read(userB.get("/api/habits"))).isEmpty();
        assertThat(userB.get("/api/tasks/" + taskAId).statusCode()).isEqualTo(404);
        assertThat(userB.send("DELETE", "/api/tasks/" + taskAId, "", tokenB, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(userB.get("/api/habits/" + habitAId).statusCode()).isEqualTo(404);
        assertThat(userB.get("/api/tasks/" + legacyTaskId).statusCode()).isEqualTo(404);

        // Conta legada continua vendo somente sua própria tarefa
        assertThat(strings(read(legacy.get("/api/tasks")), "title"))
                .containsExactly("Tarefa da conta legada");
    }

    private static List<String> strings(JsonNode node, String field) {
        return node.findValues(field).stream().map(JsonNode::asString).toList();
    }

    private Browser registerVerifyAndLogin(String email) throws Exception {
        Browser browser = new Browser();
        Token csrf = browser.token();
        assertThat(browser.send("POST", "/api/auth/register",
                "{\"email\":\"" + email + "\",\"password\":\"" + EMAIL_PASSWORD + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(201);
        String code = mailSender.lastCodeFor(email);
        assertThat(browser.send("POST", "/api/auth/verify-email",
                "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}",
                csrf, Browser.JSON).statusCode()).isEqualTo(204);
        assertThat(browser.login(email, EMAIL_PASSWORD, csrf).statusCode()).isEqualTo(204);
        return browser;
    }

    private JsonNode read(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class SimulatedInfraConfig {
        @Bean
        @Primary
        SimulatedMailSender simulatedMailSender() {
            return new SimulatedMailSender();
        }

        @Bean
        @Primary
        ControllableClock controllableClock() {
            return new ControllableClock(ZoneId.of("America/Sao_Paulo"));
        }
    }

    static final class SimulatedMailSender implements VerificationMailSender {
        record SentMail(String recipient, String code, boolean resend) {
        }

        private final List<SentMail> messages = new CopyOnWriteArrayList<>();
        private final AtomicBoolean shouldFail = new AtomicBoolean(false);

        @Override
        public void ensureConfigured() {
            if (shouldFail.get()) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Simulação de falha de envio SMTP.");
            }
        }

        @Override
        public void sendVerificationCode(String recipientEmail, String code, boolean resend) {
            ensureConfigured();
            messages.add(new SentMail(recipientEmail, code, resend));
        }

        List<SentMail> sent() {
            return messages;
        }

        String lastCodeFor(String email) {
            for (int i = messages.size() - 1; i >= 0; i--) {
                SentMail item = messages.get(i);
                if (item.recipient().equals(email)) {
                    return item.code();
                }
            }
            throw new IllegalStateException("Nenhum código enviado para " + email);
        }

        void failNext(boolean fail) {
            shouldFail.set(fail);
        }

        void reset() {
            messages.clear();
            shouldFail.set(false);
        }
    }

    static final class ControllableClock extends Clock {
        private final ZoneId zone;
        private final AtomicReference<Duration> offset = new AtomicReference<>(Duration.ZERO);

        ControllableClock(ZoneId zone) {
            this.zone = zone;
        }

        void advance(Duration delta) {
            offset.updateAndGet(current -> current.plus(delta));
        }

        void reset() {
            offset.set(Duration.ZERO);
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new ControllableClock(zone);
        }

        @Override
        public Instant instant() {
            return Instant.now().plus(offset.get());
        }
    }

    private class Browser {
        private static final String FORM = "application/x-www-form-urlencoded";
        private static final String JSON = "application/json";
        private final CookieManager cookies = new CookieManager();
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies)
                .connectTimeout(Duration.ofSeconds(5)).build();

        HttpResponse<String> get(String path) throws Exception {
            return send("GET", path, "", null, null);
        }

        HttpResponse<String> login(String username, String password, Token token) throws Exception {
            return send("POST", "/api/auth/login",
                    "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                            + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8),
                    token, FORM);
        }

        Token token() throws Exception {
            HttpResponse<String> response = get("/api/auth/csrf");
            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode body = read(response);
            return new Token(body.path("headerName").asString(), body.path("token").asString());
        }

        HttpResponse<String> send(String method, String path, String body, Token token, String contentType)
                throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", path.startsWith("/api/") ? "application/json, application/problem+json" : "*/*")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
            if (token != null) {
                request.header(token.headerName(), token.value());
            }
            if (contentType != null) {
                request.header("Content-Type", contentType);
            }
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private record Token(String headerName, String value) {
    }
}
