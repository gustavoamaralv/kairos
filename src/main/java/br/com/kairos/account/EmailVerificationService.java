package br.com.kairos.account;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
class EmailVerificationService {
    static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    static final int MAX_ATTEMPTS = 5;

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$");
    private static final Pattern PASSWORD_COMPLEXITY = Pattern.compile(
            "^(?=.*\\p{Lu})(?=.*[^\\p{L}\\p{N}\\s]).*$", Pattern.DOTALL);
    private static final Pattern CODE_PATTERN = Pattern.compile("\\d{6}");

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final VerificationMailSender mailSender;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    EmailVerificationService(AccountRepository accounts, PasswordEncoder passwordEncoder,
                             VerificationMailSender mailSender, Clock clock) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.clock = clock;
    }

    @Transactional
    RegistrationResult register(String rawEmail, String password) {
        String email = normalizeEmail(rawEmail);
        if (!isValidEmail(email)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um endereço de e-mail válido.");
        }
        validateRegistrationPassword(password);
        mailSender.ensureConfigured();

        Instant now = Instant.now(clock);
        Account existing = accounts.findLockedByEmail(email).orElse(null);
        if (existing != null) {
            if (existing.emailVerified()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma conta cadastrada com este e-mail.");
            }
            if (existing.verificationExpiresAt() != null && now.isBefore(existing.verificationExpiresAt())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Já existe um cadastro aguardando confirmação para este e-mail. Informe o código recebido ou solicite o reenvio.");
            }
        }

        String code = generateCode();
        String passwordHash = passwordEncoder.encode(password);
        String codeHash = passwordEncoder.encode(code);
        Instant expiresAt = now.plus(CODE_LIFETIME);

        Account target = existing != null ? existing : Account.pendingEmail(email, passwordHash);
        target.startVerification(passwordHash, codeHash, expiresAt, now);
        accounts.saveAndFlush(target);

        mailSender.sendVerificationCode(email, code, false);
        return new RegistrationResult(email, true);
    }

    @Transactional
    boolean verify(String rawEmail, String code) {
        String email = normalizeEmail(rawEmail);
        if (!isValidEmail(email) || code == null || !CODE_PATTERN.matcher(code).matches()) {
            return false;
        }
        Account account = accounts.findLockedByEmail(email).orElse(null);
        if (account == null || account.emailVerified()) {
            return false;
        }

        Instant now = Instant.now(clock);
        if (account.verificationCodeHash() == null
                || account.verificationExpiresAt() == null
                || !now.isBefore(account.verificationExpiresAt())
                || account.verificationAttempts() >= MAX_ATTEMPTS) {
            return false;
        }

        if (!passwordEncoder.matches(code, account.verificationCodeHash())) {
            account.recordFailedVerification(MAX_ATTEMPTS);
            return false;
        }

        account.confirmEmail();
        return true;
    }

    @Transactional
    void resend(String rawEmail) {
        mailSender.ensureConfigured();
        String email = normalizeEmail(rawEmail);
        if (!isValidEmail(email)) {
            return;
        }
        Account account = accounts.findLockedByEmail(email).orElse(null);
        if (account == null || account.emailVerified()) {
            return;
        }

        Instant now = Instant.now(clock);
        if (account.verificationLastSentAt() != null
                && now.isBefore(account.verificationLastSentAt().plus(RESEND_COOLDOWN))) {
            return;
        }

        String code = generateCode();
        account.issueVerificationCode(passwordEncoder.encode(code), now.plus(CODE_LIFETIME), now);
        mailSender.sendVerificationCode(email, code, true);
    }

    @Transactional
    void requestPasswordReset(String rawEmail) {
        mailSender.ensureConfigured();
        String email = normalizeEmail(rawEmail);
        if (!isValidEmail(email)) {
            return;
        }
        Account account = accounts.findLockedByEmail(email).orElse(null);
        if (account == null || !account.emailVerified()) {
            return;
        }
        Instant now = Instant.now(clock);
        if (account.resetLastSentAt() != null
                && now.isBefore(account.resetLastSentAt().plus(RESEND_COOLDOWN))) {
            return;
        }
        String code = generateCode();
        account.issueResetCode(passwordEncoder.encode(code), now.plus(CODE_LIFETIME), now);
        accounts.saveAndFlush(account);
        mailSender.sendPasswordResetCode(email, code);
    }

    @Transactional
    boolean resetPassword(String rawEmail, String code, String newPassword) {
        String email = normalizeEmail(rawEmail);
        validateRegistrationPassword(newPassword);
        if (!isValidEmail(email) || code == null || !CODE_PATTERN.matcher(code).matches()) {
            return false;
        }
        Account account = accounts.findLockedByEmail(email).orElse(null);
        if (account == null || !account.emailVerified()) {
            return false;
        }
        Instant now = Instant.now(clock);
        if (account.resetCodeHash() == null
                || account.resetExpiresAt() == null
                || !now.isBefore(account.resetExpiresAt())
                || account.resetAttempts() >= MAX_ATTEMPTS) {
            return false;
        }
        if (!passwordEncoder.matches(code, account.resetCodeHash())) {
            account.recordFailedReset(MAX_ATTEMPTS);
            return false;
        }
        account.completePasswordReset(passwordEncoder.encode(newPassword));
        return true;
    }

    static String normalizeEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }

    static boolean isValidEmail(String normalizedEmail) {
        return normalizedEmail != null
                && !normalizedEmail.isEmpty()
                && normalizedEmail.length() <= 254
                && normalizedEmail.indexOf('\0') < 0
                && EMAIL_PATTERN.matcher(normalizedEmail).matches();
    }

    private static void validateRegistrationPassword(String password) {
        if (password == null || password.indexOf('\0') >= 0
                || password.codePointCount(0, password.length()) < 8
                || !Passwords.fitsBcrypt(password)
                || !PASSWORD_COMPLEXITY.matcher(password).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A senha deve ter entre 8 caracteres e 72 bytes UTF-8, incluindo letra maiúscula e símbolo.");
        }
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
    }

    record RegistrationResult(String email, boolean verificationRequired) {
    }
}
