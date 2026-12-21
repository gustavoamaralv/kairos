package br.com.kairos.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("hosting")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=${KAIROS_TEST_DB_URL:jdbc:h2:mem:hosting;MODE=PostgreSQL;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=${KAIROS_TEST_DB_USER:sa}",
        "spring.datasource.password=${KAIROS_TEST_DB_PASSWORD:}"
})
class HostingSecurityHttpTest {
    private static final String ORIGINAL_PASSWORD = "Senha fictícia externa original";
    private static final String NEW_PASSWORD = "Senha fictícia externa substituta";
    private static final String STORE_PASSWORD = "pkcs12-ficticio";
    @TempDir
    static Path temporary;

    @LocalServerPort
    int port;
    @Autowired
    AccountService accounts;
    @Autowired
    ObjectMapper json;

    @DynamicPropertySource
    static void tls(DynamicPropertyRegistry registry) throws Exception {
        Path keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
        if (!Files.isRegularFile(keytool)) {
            keytool = keytool.resolveSibling("keytool.exe");
        }
        var process = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "hosting-test",
                "-keyalg", "EC", "-dname", "CN=127.0.0.1", "-ext", "SAN=IP:127.0.0.1",
                "-validity", "2", "-storetype", "PKCS12", "-keystore", keyStore().toString(),
                "-storepass", STORE_PASSWORD).redirectErrorStream(true).start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Tempo excedido ao gerar certificado fictício.");
        }
        assertThat(process.exitValue())
                .withFailMessage(new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                .isZero();
        registry.add("KAIROS_TLS_KEY_STORE", () -> keyStore().toUri().toString());
        registry.add("KAIROS_TLS_KEY_STORE_PASSWORD", () -> STORE_PASSWORD);
    }

    @Test
    void exigeTlsEEmiteCookieSeguro() throws Exception {
        try (var browser = client()) {
            var response = csrf(browser);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue("Strict-Transport-Security")).isPresent();
            assertThat(response.headers().firstValue("Set-Cookie").orElseThrow())
                    .contains("KAIROS_SESSION=", "; Secure", "HttpOnly", "SameSite=Strict");
        }

        try (var plain = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
                    .timeout(Duration.ofSeconds(5)).header("X-Forwarded-Proto", "https").GET().build();
            var refused = plain.send(request, HttpResponse.BodyHandlers.discarding());
            assertThat(refused.statusCode()).isBetween(400, 499);
            assertThat(refused.headers().firstValue("Set-Cookie")).isEmpty();
        }
    }

    @Test
    void devolve429ComMesmoComportamentoParaNomeExistenteEInexistente() throws Exception {
        accounts.provision("hosting.limite", ORIGINAL_PASSWORD);
        try (var browser = client()) {
            var token = json.readTree(csrf(browser).body());
            for (int attempt = 1; attempt <= 9; attempt++) {
                for (String username : new String[]{"hosting.limite", "hosting.inexistente"}) {
                    var response = login(browser, token, username, "Senha fictícia errada", attempt);
                    assertThat(response.statusCode()).isEqualTo(attempt <= 8 ? 401 : 429);
                    if (attempt == 9) {
                        assertThat(response.headers().firstValueAsLong("Retry-After").orElseThrow()).isBetween(1L, 300L);
                    }
                }
            }
            assertThat(login(browser, token, "hosting.outro", ORIGINAL_PASSWORD, 1).statusCode()).isEqualTo(401);
        }
    }

    @Test
    void trocaSenhaMantendoIdentidadeDaConta() throws Exception {
        accounts.provision("hosting.troca", ORIGINAL_PASSWORD);
        long accountId = accounts.loadUserByUsername("hosting.troca").accountId();
        accounts.rotatePassword("hosting.troca", NEW_PASSWORD);
        assertThat(accounts.loadUserByUsername("hosting.troca").accountId()).isEqualTo(accountId);
        try (var browser = client()) {
            var token = json.readTree(csrf(browser).body());
            assertThat(login(browser, token, "hosting.troca", ORIGINAL_PASSWORD, 1).statusCode()).isEqualTo(401);
            assertThat(login(browser, token, "hosting.troca", NEW_PASSWORD, 1).statusCode()).isEqualTo(204);
        }
    }

    private static Path keyStore() {
        return temporary.resolve("hosting-test.p12");
    }

    private HttpClient client() throws Exception {
        var store = KeyStore.getInstance(keyStore().toFile(), STORE_PASSWORD.toCharArray());
        var trusted = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trusted.init(store);
        var tls = SSLContext.getInstance("TLS");
        tls.init(null, trusted.getTrustManagers(), null);
        return HttpClient.newBuilder().sslContext(tls).cookieHandler(new CookieManager())
                .connectTimeout(Duration.ofSeconds(5)).build();
    }

    private HttpResponse<String> csrf(HttpClient browser) throws Exception {
        var request = HttpRequest.newBuilder(uri("/api/auth/csrf")).timeout(Duration.ofSeconds(5)).GET().build();
        return browser.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> login(HttpClient browser, JsonNode csrf, String username,
                                       String password, int forwardedAddress) throws Exception {
        String body = "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);
        var request = HttpRequest.newBuilder(uri("/api/auth/login")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header(csrf.path("headerName").asString(), csrf.path("token").asString())
                .header("X-Forwarded-For", "192.0.2." + forwardedAddress)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return browser.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("https://127.0.0.1:" + port + path);
    }
}
