package br.com.kairos.account;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
class AccountService implements UserDetailsService {
    private static final Pattern USERNAME = Pattern.compile("[a-z0-9][a-z0-9_.-]{2,39}");

    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;

    AccountService(AccountRepository accounts, PasswordEncoder passwordEncoder) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public AccountPrincipal loadUserByUsername(String username) {
        if (username == null || username.indexOf('\0') >= 0) {
            throw unavailable();
        }
        String trimmed = username.strip();
        Optional<Account> found;
        if (trimmed.contains("@")) {
            String email = trimmed.toLowerCase(Locale.ROOT);
            found = EmailVerificationService.isValidEmail(email)
                    ? accounts.findByEmail(email).filter(Account::emailVerified)
                    : Optional.empty();
        } else {
            found = USERNAME.matcher(trimmed).matches()
                    ? accounts.findByUsername(trimmed).filter(account -> account.email() == null)
                    : Optional.empty();
        }
        return found.map(AccountPrincipal::new).orElseThrow(AccountService::unavailable);
    }

    @Transactional
    void provision(String username, String password) {
        validateCredentials(username, password);
        if (accounts.existsByUsername(username)) {
            throw new IllegalArgumentException("Nome de usuário já provisionado.");
        }
        accounts.save(new Account(username, passwordEncoder.encode(password)));
    }

    @Transactional
    void rotatePassword(String username, String password) {
        if (username == null) {
            throw new IllegalArgumentException("Conta indisponível.");
        }
        String trimmed = username.strip();
        Account account;
        if (trimmed.contains("@")) {
            String email = trimmed.toLowerCase(Locale.ROOT);
            if (!EmailVerificationService.isValidEmail(email)) {
                throw new IllegalArgumentException("Informe um e-mail válido.");
            }
            validateAdminPassword(password);
            account = accounts.findByEmail(email)
                    .filter(Account::emailVerified)
                    .orElseThrow(() -> new IllegalArgumentException("Conta indisponível."));
        } else {
            validateCredentials(trimmed, password);
            account = accounts.findByUsername(trimmed)
                    .orElseThrow(() -> new IllegalArgumentException("Conta indisponível."));
        }
        if (passwordEncoder.matches(password, account.passwordHash())) {
            throw new IllegalArgumentException("Escolha uma senha diferente da atual.");
        }
        account.replacePasswordHash(passwordEncoder.encode(password));
    }

    private static void validateCredentials(String username, String password) {
        if (!USERNAME.matcher(username).matches()) {
            throw new IllegalArgumentException("Use de 3 a 40 caracteres: a-z, 0-9, ponto, hífen ou sublinhado.");
        }
        validateAdminPassword(password);
    }

    private static void validateAdminPassword(String password) {
        if (password == null || password.isBlank() || password.indexOf('\0') >= 0
                || password.codePointCount(0, password.length()) < 15 || !Passwords.fitsBcrypt(password)) {
            throw new IllegalArgumentException("A senha deve ter pelo menos 15 caracteres e até 72 bytes UTF-8.");
        }
    }

    private static UsernameNotFoundException unavailable() {
        return new UsernameNotFoundException("Conta indisponível.");
    }
}
