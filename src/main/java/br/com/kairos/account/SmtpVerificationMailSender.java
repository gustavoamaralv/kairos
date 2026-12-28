package br.com.kairos.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
class SmtpVerificationMailSender implements VerificationMailSender {
    private static final Logger log = LoggerFactory.getLogger(SmtpVerificationMailSender.class);
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_REPLY_LINES = 64;
    private static final int MAX_REPLY_LINE_LENGTH = 2_048;

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String fromAddress;
    private final boolean smtpAuth;
    private final boolean startTls;
    private final boolean implicitSsl;
    private final SSLContext sslContext;

    @Autowired
    SmtpVerificationMailSender(
            @Value("${kairos.mail.host:}") String host,
            @Value("${kairos.mail.port:587}") int port,
            @Value("${kairos.mail.username:}") String username,
            @Value("${kairos.mail.password:}") String password,
            @Value("${kairos.mail.from:}") String fromAddress,
            @Value("${kairos.mail.smtp.auth:true}") boolean smtpAuth,
            @Value("${kairos.mail.smtp.starttls:true}") boolean startTls,
            @Value("${kairos.mail.smtp.ssl:false}") boolean implicitSsl) {
        this(host, port, username, password, fromAddress, smtpAuth, startTls, implicitSsl, null);
    }

    SmtpVerificationMailSender(String host, int port, String username, String password, String fromAddress,
                               boolean smtpAuth, boolean startTls, boolean implicitSsl, SSLContext sslContext) {
        this.host = host == null ? "" : host.strip();
        this.port = port;
        this.username = username == null ? "" : username.strip();
        this.password = password == null ? "" : password;
        String configuredFrom = fromAddress == null ? "" : fromAddress.strip();
        this.fromAddress = configuredFrom.isEmpty() ? this.username : configuredFrom;
        this.smtpAuth = smtpAuth;
        this.startTls = startTls;
        this.implicitSsl = implicitSsl;
        this.sslContext = sslContext;
    }

    @Override
    public void ensureConfigured() {
        if (host.isBlank() || containsControlChars(host)
                || port <= 0 || port > 65535
                || fromAddress.isBlank() || containsControlChars(fromAddress)
                || !EmailVerificationService.isValidEmail(fromAddress.toLowerCase(Locale.ROOT))
                || (smtpAuth && (username.isBlank() || password.isEmpty()
                        || containsControlChars(username) || containsControlChars(password)))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O envio de e-mail ainda não está configurado neste ambiente.");
        }
        if (!implicitSsl && !startTls && !isLoopbackHost(host)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O envio de e-mail exige conexão TLS para servidores externos.");
        }
    }

    @Override
    public void sendVerificationCode(String recipientEmail, String code, boolean resend) {
        ensureConfigured();
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Código de verificação inválido.");
        }
        String subject = resend
                ? "Novo código de verificação do KAIROS"
                : "Código de verificação do KAIROS";
        String body = (resend ? "Seu novo código de verificação é " : "Seu código de verificação é ")
                + code
                + ". Ele expira em 10 minutos e pode ser utilizado apenas uma vez.\r\n\r\n"
                + "Se você não solicitou este cadastro no KAIROS, ignore esta mensagem.";
        try {
            deliver(sanitizeAddress(fromAddress), sanitizeAddress(recipientEmail), subject, body);
        } catch (IOException ex) {
            log.warn("Falha SMTP durante {}. Exceção: {}", resend ? "reenvio" : "cadastro",
                    ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível enviar o e-mail agora. Tente novamente mais tarde.");
        }
    }

    @Override
    public void sendPasswordResetCode(String recipientEmail, String code) {
        ensureConfigured();
        if (code == null || !code.matches("\\d{6}")) {
            throw new IllegalArgumentException("Código de recuperação inválido.");
        }
        String subject = "Código para redefinir sua senha no KAIROS";
        String body = "Seu código para redefinir a senha no KAIROS é "
                + code
                + ". Ele expira em 10 minutos e pode ser utilizado apenas uma vez.\r\n\r\n"
                + "Se você não solicitou a recuperação de senha, ignore esta mensagem.";
        try {
            deliver(sanitizeAddress(fromAddress), sanitizeAddress(recipientEmail), subject, body);
        } catch (IOException ex) {
            log.warn("Falha SMTP durante recuperação de senha. Exceção: {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível enviar o e-mail agora. Tente novamente mais tarde.");
        }
    }

    private void deliver(String sender, String recipient, String subject, String body) throws IOException {
        SSLSocketFactory tlsFactory = sslContext != null
                ? sslContext.getSocketFactory()
                : (SSLSocketFactory) SSLSocketFactory.getDefault();
        try (Socket raw = openInitialSocket(tlsFactory)) {
            Socket active = raw;
            try {
                BufferedReader reader = reader(active);
                BufferedWriter writer = writer(active);

                expect(reader, 220);
                List<String> capabilities = ehlo(reader, writer);

                if (!implicitSsl && startTls) {
                    if (!advertisesCapability(capabilities, "STARTTLS")) {
                        throw new IOException("Servidor SMTP não anunciou suporte a STARTTLS.");
                    }
                    sendLine(writer, "STARTTLS");
                    expect(reader, 220);
                    SSLSocket upgraded = (SSLSocket) tlsFactory.createSocket(active, host, port, true);
                    active = upgraded;
                    upgraded.setSoTimeout(READ_TIMEOUT_MS);
                    configureTls(upgraded);
                    upgraded.startHandshake();
                    verifyNegotiatedTls(upgraded);
                    reader = reader(active);
                    writer = writer(active);
                    capabilities = ehlo(reader, writer);
                }

                if (smtpAuth) {
                    authenticate(reader, writer, capabilities);
                }

                sendLine(writer, "MAIL FROM:<" + sender + ">");
                expect(reader, 250);
                sendLine(writer, "RCPT TO:<" + recipient + ">");
                Reply rcpt = readReply(reader);
                if (rcpt.code() != 250 && rcpt.code() != 251) {
                    throw new IOException("Destinatário recusado pelo servidor SMTP: " + rcpt.code());
                }
                sendLine(writer, "DATA");
                expect(reader, 354);

                writer.write(buildMimeMessage(sender, recipient, subject, body));
                writer.write("\r\n.\r\n");
                writer.flush();
                expect(reader, 250);

                sendLine(writer, "QUIT");
                readReply(reader);
            } finally {
                if (active != raw) {
                    active.close();
                }
            }
        }
    }

    private Socket openInitialSocket(SSLSocketFactory tlsFactory) throws IOException {
        Socket base = new Socket();
        try {
            base.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            base.setSoTimeout(READ_TIMEOUT_MS);
            if (!implicitSsl) {
                return base;
            }
            SSLSocket tls = (SSLSocket) tlsFactory.createSocket(base, host, port, true);
            tls.setSoTimeout(READ_TIMEOUT_MS);
            configureTls(tls);
            tls.startHandshake();
            verifyNegotiatedTls(tls);
            return tls;
        } catch (IOException | RuntimeException ex) {
            try {
                base.close();
            } catch (IOException suppressed) {
                ex.addSuppressed(suppressed);
            }
            throw ex;
        }
    }

    private void configureTls(SSLSocket socket) throws IOException {
        socket.setEnabledProtocols(supportedModernTls(socket.getSupportedProtocols()));
        SSLParameters parameters = socket.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        socket.setSSLParameters(parameters);
    }

    private static void verifyNegotiatedTls(SSLSocket socket) throws IOException {
        SSLSession session = socket.getSession();
        String protocol = session == null ? "" : session.getProtocol();
        if (session == null || !session.isValid()
                || (!"TLSv1.3".equals(protocol) && !"TLSv1.2".equals(protocol))) {
            throw new IOException("Sessão TLS inválida ou protocolo abaixo de TLS 1.2.");
        }
    }

    static String[] supportedModernTls(String[] supported) throws IOException {
        List<String> enabled = new ArrayList<>();
        if (supported != null) {
            for (String protocol : supported) {
                if ("TLSv1.3".equals(protocol) || "TLSv1.2".equals(protocol)) {
                    enabled.add(protocol);
                }
            }
        }
        if (enabled.isEmpty()) {
            throw new IOException("Protocolo TLS 1.2 ou 1.3 indisponível.");
        }
        return enabled.toArray(String[]::new);
    }

    private static boolean advertisesCapability(List<String> capabilities, String token) {
        for (String line : capabilities) {
            if (line.length() >= 4 && line.substring(4).trim().toUpperCase(Locale.ROOT).startsWith(token)) {
                return true;
            }
        }
        return false;
    }

    private List<String> ehlo(BufferedReader reader, BufferedWriter writer) throws IOException {
        sendLine(writer, "EHLO kairos.local");
        Reply reply = readReply(reader);
        if (reply.code() != 250) {
            throw new IOException("Resposta inesperada ao EHLO: " + reply.code());
        }
        return reply.lines();
    }

    private void authenticate(BufferedReader reader, BufferedWriter writer, List<String> capabilities)
            throws IOException {
        boolean advertisesLoginOnly = false;
        boolean advertisesPlain = false;
        for (String line : capabilities) {
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.contains("AUTH")) {
                if (upper.contains("PLAIN")) {
                    advertisesPlain = true;
                }
                if (upper.contains("LOGIN")) {
                    advertisesLoginOnly = !advertisesPlain;
                }
            }
        }
        if (!advertisesLoginOnly) {
            byte[] tokenBytes = ("\0" + username + "\0" + password).getBytes(StandardCharsets.UTF_8);
            String plainToken = Base64.getEncoder().encodeToString(tokenBytes);
            sendLine(writer, "AUTH PLAIN " + plainToken);
            Reply auth = readReply(reader);
            if (auth.code() == 235) {
                return;
            }
            if (auth.code() != 504 && auth.code() != 502) {
                throw new IOException("Falha na autenticação SMTP: " + auth.code());
            }
        }
        sendLine(writer, "AUTH LOGIN");
        expect(reader, 334);
        sendLine(writer, Base64.getEncoder().encodeToString(username.getBytes(StandardCharsets.UTF_8)));
        expect(reader, 334);
        sendLine(writer, Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8)));
        expect(reader, 235);
    }

    private static String buildMimeMessage(String sender, String recipient, String subject, String body) {
        String encodedSubject = "=?UTF-8?B?"
                + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8))
                + "?=";
        String encodedBody = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(body.getBytes(StandardCharsets.UTF_8));
        String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC));
        return "From: KAIROS <" + sender + ">\r\n"
                + "To: <" + recipient + ">\r\n"
                + "Date: " + date + "\r\n"
                + "Message-ID: <" + UUID.randomUUID() + "@kairos.local>\r\n"
                + "Subject: " + encodedSubject + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + encodedBody;
    }

    static String sanitizeAddress(String address) throws IOException {
        String clean = address == null ? "" : address.strip().toLowerCase(Locale.ROOT);
        if (clean.isEmpty() || containsControlChars(clean)
                || clean.indexOf('<') >= 0 || clean.indexOf('>') >= 0
                || !EmailVerificationService.isValidEmail(clean)) {
            throw new IOException("Endereço de e-mail inválido para envelope SMTP.");
        }
        return clean;
    }

    private static boolean containsControlChars(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\0' || c == '\r' || c == '\n') {
                return true;
            }
        }
        return false;
    }

    private static boolean isLoopbackHost(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return "127.0.0.1".equals(lower) || "localhost".equals(lower) || "::1".equals(lower) || "[::1]".equals(lower);
    }

    private static BufferedReader reader(Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
    }

    private static BufferedWriter writer(Socket socket) throws IOException {
        return new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII));
    }

    private static void sendLine(BufferedWriter writer, String command) throws IOException {
        if (containsControlChars(command)) {
            throw new IOException("Comando SMTP contém caracteres de controle inválidos.");
        }
        writer.write(command);
        writer.write("\r\n");
        writer.flush();
    }

    private static void expect(BufferedReader reader, int expectedCode) throws IOException {
        Reply reply = readReply(reader);
        if (reply.code() != expectedCode) {
            throw new IOException("Código SMTP inesperado: " + reply.code());
        }
    }

    private static Reply readReply(BufferedReader reader) throws IOException {
        List<String> lines = new ArrayList<>();
        int code = -1;
        while (true) {
            if (lines.size() >= MAX_REPLY_LINES) {
                throw new IOException("Excesso de linhas na resposta SMTP.");
            }
            String line = reader.readLine();
            if (line == null || line.length() < 3 || line.length() > MAX_REPLY_LINE_LENGTH) {
                throw new IOException("Resposta SMTP truncada ou acima do limite.");
            }
            try {
                code = Integer.parseInt(line.substring(0, 3));
            } catch (NumberFormatException ex) {
                throw new IOException("Código SMTP inválido.", ex);
            }
            lines.add(line);
            if (line.length() == 3 || line.charAt(3) != '-') {
                return new Reply(code, lines);
            }
        }
    }

    private record Reply(int code, List<String> lines) {
    }
}
