package br.com.kairos.account;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmtpVerificationMailSenderTest {
    private static final String STORE_PASSWORD = "smtp-tls-ficticio";

    @TempDir
    Path tempDir;

    @Test
    void rejeitaAmbienteSemConfiguracaoOuSemTlsExterno() {
        var unconfigured = new SmtpVerificationMailSender("", 587, "", "", "", true, true, false);
        assertThatThrownBy(unconfigured::ensureConfigured)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        var externalWithoutTls = new SmtpVerificationMailSender(
                "smtp.example.test", 25, "user@example.test", "segredo-ficticio",
                "user@example.test", true, false, false);
        assertThatThrownBy(externalWithoutTls::ensureConfigured)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        var injectedNullInUser = new SmtpVerificationMailSender(
                "smtp.example.test", 587, "user\0admin@example.test", "segredo-ficticio",
                "user@example.test", true, true, false);
        assertThatThrownBy(injectedNullInUser::ensureConfigured)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        assertThatThrownBy(() -> SmtpVerificationMailSender.supportedModernTls(new String[]{"TLSv1", "TLSv1.1"}))
                .isInstanceOf(java.io.IOException.class);
        assertThatThrownBy(() -> SmtpVerificationMailSender.sanitizeAddress("alvo@kairos.test\r\nRCPT TO:<outro@kairos.test>"))
                .isInstanceOf(java.io.IOException.class);
        assertThatThrownBy(() -> SmtpVerificationMailSender.sanitizeAddress("alvo@kairos.test SIZE=999"))
                .isInstanceOf(java.io.IOException.class);
    }

    @Test
    void abortaStartTlsSeServidorRemoverCapacidadeOuApresentarCertificadoInvalido() throws Exception {
        // 1) Stripping de STARTTLS no EHLO deve falhar fechado (503) antes de enviar credenciais
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<List<String>> received = pool.submit(() -> {
                List<String> cmds = new ArrayList<>();
                try (Socket client = server.accept()) {
                    client.setSoTimeout(5_000);
                    var reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                    var writer = new BufferedWriter(new OutputStreamWriter(client.getOutputStream(), StandardCharsets.US_ASCII));
                    reply(writer, "220 127.0.0.1 ESMTP Stripped");
                    cmds.add(reader.readLine());
                    reply(writer, "250-127.0.0.1\r\n250 AUTH PLAIN");
                }
                return cmds;
            });
            var sender = new SmtpVerificationMailSender(
                    "127.0.0.1", server.getLocalPort(), "remetente@kairos.test", "segredo-super-sensivel",
                    "remetente@kairos.test", true, true, false);
            assertThatThrownBy(() -> sender.sendVerificationCode("dest@kairos.test", "123456", false))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            List<String> transcript = received.get(5, TimeUnit.SECONDS);
            assertThat(transcript).containsExactly("EHLO kairos.local");
        }
    }

    @Test
    void enviaCodigoViaStartTlsComValidacaoDeIdentidadeEAuthPlain() throws Exception {
        Path keystorePath = tempDir.resolve("smtp-test.p12");
        Path keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
        if (!Files.isRegularFile(keytool)) {
            keytool = keytool.resolveSibling("keytool.exe");
        }
        Process gen = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "smtp-test",
                "-keyalg", "EC", "-dname", "CN=127.0.0.1", "-ext", "SAN=IP:127.0.0.1",
                "-validity", "2", "-storetype", "PKCS12", "-keystore", keystorePath.toString(),
                "-storepass", STORE_PASSWORD).redirectErrorStream(true).start();
        assertThat(gen.waitFor(30, TimeUnit.SECONDS)).isTrue();
        assertThat(gen.exitValue()).isZero();

        KeyStore store = KeyStore.getInstance(keystorePath.toFile(), STORE_PASSWORD.toCharArray());
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(store, STORE_PASSWORD.toCharArray());
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(store);
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);

        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
             ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<List<String>> transcriptFuture = pool.submit(() -> {
                List<String> lines = new ArrayList<>();
                try (Socket client = server.accept()) {
                    client.setSoTimeout(10_000);
                    var reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                    var writer = new BufferedWriter(new OutputStreamWriter(client.getOutputStream(), StandardCharsets.US_ASCII));
                    reply(writer, "220 127.0.0.1 ESMTP KairosTest");
                    lines.add(reader.readLine()); // EHLO
                    reply(writer, "250-127.0.0.1\r\n250 STARTTLS");
                    lines.add(reader.readLine()); // STARTTLS
                    reply(writer, "220 Ready for TLS");

                    SSLSocket sslClient = (SSLSocket) tls.getSocketFactory()
                            .createSocket(client, "127.0.0.1", server.getLocalPort(), true);
                    sslClient.setUseClientMode(false);
                    sslClient.startHandshake();

                    reader = new BufferedReader(new InputStreamReader(sslClient.getInputStream(), StandardCharsets.US_ASCII));
                    writer = new BufferedWriter(new OutputStreamWriter(sslClient.getOutputStream(), StandardCharsets.US_ASCII));
                    lines.add(reader.readLine()); // EHLO pós-TLS
                    reply(writer, "250-127.0.0.1\r\n250 AUTH PLAIN LOGIN");
                    lines.add(reader.readLine()); // AUTH PLAIN
                    reply(writer, "235 Authentication succeeded");
                    lines.add(reader.readLine()); // MAIL FROM
                    reply(writer, "250 OK");
                    lines.add(reader.readLine()); // RCPT TO
                    reply(writer, "250 OK");
                    lines.add(reader.readLine()); // DATA
                    reply(writer, "354 End data with <CR><LF>.<CR><LF>");

                    StringBuilder data = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null && !".".equals(line)) {
                        data.append(line).append('\n');
                    }
                    lines.add("DATA_BODY:" + data);
                    reply(writer, "250 Queued");
                    lines.add(reader.readLine()); // QUIT
                    reply(writer, "221 Bye");
                }
                return lines;
            });

            var sender = new SmtpVerificationMailSender(
                    "127.0.0.1", server.getLocalPort(), "remetente@kairos.test", "senha-app-ficticia",
                    "remetente@kairos.test", true, true, false, tls);
            sender.sendVerificationCode("destinatario@kairos.test", "482915", false);

            List<String> transcript = transcriptFuture.get(10, TimeUnit.SECONDS);
            assertThat(transcript).contains("STARTTLS", "MAIL FROM:<remetente@kairos.test>",
                    "RCPT TO:<destinatario@kairos.test>", "QUIT");
            String rawData = transcript.stream().filter(item -> item.startsWith("DATA_BODY:")).findFirst().orElseThrow();
            String base64Payload = rawData.substring(rawData.indexOf("\n\n") + 2).replace("\n", "");
            String decodedBody = new String(Base64.getDecoder().decode(base64Payload), StandardCharsets.UTF_8);
            assertThat(decodedBody).contains("482915", "10 minutos");
        }
    }

    private static void reply(BufferedWriter writer, String text) throws Exception {
        writer.write(text);
        writer.write("\r\n");
        writer.flush();
    }
}
