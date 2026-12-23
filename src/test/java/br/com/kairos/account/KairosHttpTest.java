package br.com.kairos.account;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:kairos;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
class KairosHttpTest {
    private static final String PASSWORD = "Senha fictícia para testes 27";
    private static final String TASK = """
            {"title":"  Ler um capítulo  ","notes":"Quarto capítulo","scheduledTime":"08:30","durationMinutes":25}
            """;

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate database;

    @Autowired
    ObjectMapper json;

    @Autowired
    java.time.Clock clock;

    @BeforeAll
    static void contasFicticias(@Autowired AccountService accounts) {
        accounts.provision("teste.alfa", PASSWORD);
        accounts.provision("teste.beta", PASSWORD);
    }

    @Test
    void paginaInicialTemCspEApiExigeSessao() throws Exception {
        Browser guest = new Browser();
        var home = guest.get("/");
        assertThat(home.statusCode()).isEqualTo(200);
        assertThat(home.body()).contains("name=\"viewport\"", "KAIROS",
                "<form id=\"login-form\" class=\"panel\" method=\"post\" action=\"/api/auth/login\">");
        assertThat(home.headers().firstValue("Content-Security-Policy")).hasValueSatisfying(
                policy -> assertThat(policy).contains("frame-ancestors 'none'"));
        assertThat(guest.get("/app.css").statusCode()).isEqualTo(200);
        assertThat(guest.get("/app.js").statusCode()).isEqualTo(200);
        assertThat(guest.get("/api/tasks").statusCode()).isEqualTo(401);
        assertThat(guest.get("/api/auth/session").statusCode()).isEqualTo(401);
        assertThat(clock.getZone().getId()).isEqualTo("America/Sao_Paulo");
    }

    @Test
    void loginProtegidoRotacionaSessaoELogoutInvalidaAcesso() throws Exception {
        Browser guest = new Browser();
        var csrfResponse = guest.get("/api/auth/csrf");
        var cookie = csrfResponse.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie).contains("KAIROS_SESSION=", "HttpOnly", "SameSite=Strict").doesNotContain("; Secure");
        var previousId = guest.sessionCookie();
        var initialToken = guest.token(csrfResponse);
        assertThat(guest.send("POST", "/api/auth/login", "username=teste.alfa", null, Browser.FORM).statusCode())
                .isEqualTo(403);
        assertThat(guest.login("teste.alfa", "senha fictícia inválida", initialToken).statusCode()).isEqualTo(401);
        assertThat(guest.login("teste.alfa", "é".repeat(37), initialToken).statusCode()).isEqualTo(401);
        assertThat(guest.login("teste" + (char) 0, PASSWORD, initialToken).statusCode()).isEqualTo(401);
        assertThat(guest.login("teste.alfa", PASSWORD, initialToken).statusCode()).isEqualTo(204);
        assertThat(guest.sessionCookie()).isNotEqualTo(previousId);
        assertThat(read(guest.get("/api/auth/session")).path("username").asString()).isEqualTo("teste.alfa");

        assertThat(guest.send("POST", "/api/tasks", TASK, initialToken, Browser.JSON).statusCode()).isEqualTo(403);
        assertThat(guest.send("POST", "/api/auth/logout", "", null, Browser.FORM).statusCode()).isEqualTo(403);
        guest.get("/api/auth/logout");
        assertThat(guest.get("/api/tasks").statusCode()).isEqualTo(200);
        assertThat(guest.send("POST", "/api/auth/logout", "", guest.token(), Browser.FORM).statusCode()).isEqualTo(204);
        assertThat(guest.get("/api/tasks").statusCode()).isEqualTo(401);
    }

    @Test
    void agendaIndependeDaConclusaoEPermiteRemoverData() throws Exception {
        Browser owner = signedIn("teste.alfa");
        var token = owner.token();
        var created = owner.send("POST", "/api/tasks", TASK, token, Browser.JSON);
        String path = created.headers().firstValue("Location").orElseThrow();
        assertThat(read(created).path("scheduledDate").isNull()).isTrue();
        for (String date : java.util.List.of("2028-02-29", "2028-03-01")) {
            String body = """
                    {"title":"Agenda","scheduledDate":"%s"}
                    """.formatted(date);
            assertThat(owner.send("PUT", path, body, token, Browser.JSON).statusCode()).isEqualTo(200);
            assertThat(read(owner.get(path)).path("scheduledDate").asString()).isEqualTo(date);
        }
        var completed = owner.send("PATCH", path + "/completion?confirmedScheduledDate=2028-03-01",
                "{\"completed\":true}", token, Browser.JSON);
        assertThat(completed.statusCode()).isEqualTo(200);
        assertThat(read(completed).path("scheduledDate").asString()).isEqualTo("2028-03-01");
        assertThat(signedIn("teste.beta").get(path).statusCode()).isEqualTo(404);
        assertThat(read(owner.send("PUT", path, TASK, token, Browser.JSON)).path("scheduledDate").isNull()).isTrue();
    }

    @Test
    void crudPersisteDadosEIsolaDuasContas() throws Exception {
        Browser owner = signedIn("teste.alfa");
        Browser other = signedIn("teste.beta");
        var token = owner.token();
        var created = owner.send("POST", "/api/tasks", TASK, token, Browser.JSON);
        assertThat(created.statusCode()).isEqualTo(201);
        String path = created.headers().firstValue("Location").orElseThrow();
        long id = read(created).path("id").asLong();
        assertThat(read(created).path("title").asString()).isEqualTo("Ler um capítulo");
        assertThat(read(created).path("completed").asBoolean()).isFalse();
        assertThat(read(owner.get("/api/tasks")).findValues("id")).anyMatch(value -> value.asLong() == id);
        assertThat(read(other.get("/api/tasks")).findValues("id")).noneMatch(value -> value.asLong() == id);
        assertThat(other.get(path).statusCode()).isEqualTo(404);
        var otherToken = other.token();
        assertThat(other.send("PUT", path, TASK, otherToken, Browser.JSON).statusCode()).isEqualTo(404);
        assertThat(other.send("PATCH", path + "/completion", "{\"completed\":true}", otherToken, Browser.JSON)
                .statusCode()).isEqualTo(404);
        assertThat(other.send("DELETE", path, "", otherToken, Browser.JSON).statusCode()).isEqualTo(404);

        var updated = owner.send("PUT", path, "{\"title\":\"Ler e revisar\"}", token, Browser.JSON);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(database.queryForObject("SELECT title FROM task WHERE id = ?", String.class, id))
                .isEqualTo("Ler e revisar");
        assertThat(read(signedIn("teste.alfa").get(path)).path("title").asString()).isEqualTo("Ler e revisar");

        var completed = owner.send("PATCH", path + "/completion", "{\"completed\":true}", token, Browser.JSON);
        assertThat(completed.statusCode()).isEqualTo(200);
        assertThat(read(completed).path("completed").asBoolean()).isTrue();
        var reopened = owner.send("PATCH", path + "/completion", "{\"completed\":false}", token, Browser.JSON);
        assertThat(reopened.statusCode()).isEqualTo(200);
        assertThat(read(reopened).path("completed").asBoolean()).isFalse();
        assertThat(owner.send("DELETE", path, "", token, Browser.JSON).statusCode()).isEqualTo(204);
        assertThat(owner.get(path).statusCode()).isEqualTo(404);
    }

    @Test
    void rejeitaEntradaInvalidaEIdentidadeEnviadaPeloCliente() throws Exception {
        Browser owner = signedIn("teste.alfa");
        var token = owner.token();
        var invalid = owner.send("POST", "/api/tasks", "{\"title\":\" \",\"durationMinutes\":0}", token, Browser.JSON);
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(read(invalid).path("fields").has("title")).as("erros da API: %s", invalid.body()).isTrue();
        assertThat(read(invalid).path("fields").has("durationMinutes")).isTrue();
        for (String body : new String[]{
                "{\"title\":\"Tarefa\",\"ownerId\":5}",
                "{\"title\":\"Tarefa\",\"scheduledDate\":\"2027-02-29\"}",
                "{\"title\":\"Tarefa\",\"scheduledTime\":\"25:00\"}",
                "{\"title\":\"Tarefa\",\"scheduledTime\":\"08:00:01\"}",
                "{\"title\":\"Tarefa\",\"durationMinutes\":1.5}",
                "{\"title\":\"Tarefa\\u0000\"}",
                "{\"title\":\"Tarefa\",\"notes\":\"Nota\\u0000\"}",
                "{"
        }) {
            assertThat(owner.send("POST", "/api/tasks", body, token, Browser.JSON).statusCode()).isEqualTo(400);
        }
        assertThat(owner.get("/api/tasks/abc").statusCode()).isEqualTo(400);
    }

    @Test
    void provisionamentoRestringeIdentidadeEGuardaHash(@Autowired AccountService accounts) throws Exception {
        String hash = database.queryForObject(
                "SELECT password_hash FROM kairos_user WHERE username = ?", String.class, "teste.alfa");
        assertThat(hash).startsWith("$2a$12$").hasSize(60).isNotEqualTo(PASSWORD);
        assertThatThrownBy(() -> accounts.provision("teste.alfa", PASSWORD)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> accounts.provision("teste.curta", "curta")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> accounts.provision("teste.bytes", "é".repeat(37))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> accounts.provision("Nome inválido", PASSWORD)).isInstanceOf(IllegalArgumentException.class);
        Browser guest = new Browser();
        assertThat(guest.send("POST", "/api/auth/register", "{}", null, Browser.JSON).statusCode())
                .isEqualTo(403);
        assertThat(guest.send("POST", "/api/auth/register", "{}", guest.token(), Browser.JSON).statusCode())
                .isEqualTo(400);
    }

    private Browser signedIn(String username) throws Exception {
        Browser browser = new Browser();
        assertThat(browser.login(username, PASSWORD, browser.token()).statusCode()).isEqualTo(204);
        return browser;
    }

    private JsonNode read(HttpResponse<String> response) {
        return json.readTree(response.body());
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

        String sessionCookie() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(cookie -> cookie.getName().equals("KAIROS_SESSION"))
                    .findFirst().orElseThrow().getValue();
        }

        Token token() throws Exception {
            return token(get("/api/auth/csrf"));
        }

        Token token(HttpResponse<String> response) {
            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode body = read(response);
            return new Token(body.path("headerName").asString(), body.path("token").asString());
        }

        HttpResponse<String> send(String method, String path, String body, Token token, String contentType)
                throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(10)).header("Accept",
                            path.startsWith("/api/") ? "application/json, application/problem+json" : "*/*")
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
