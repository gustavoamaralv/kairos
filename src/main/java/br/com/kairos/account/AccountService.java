package br.com.kairos.account;

import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        return Optional.ofNullable(username)
                .filter(USERNAME.asMatchPredicate())
                .flatMap(accounts::findByUsername)
                .map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("Conta indisponível."));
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
        validateCredentials(username, password);
        Account account = accounts.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Conta indisponível."));
        if (passwordEncoder.matches(password, account.passwordHash())) {
            throw new IllegalArgumentException("Escolha uma senha diferente da atual.");
        }
        account.replacePasswordHash(passwordEncoder.encode(password));
    }

    private static void validateCredentials(String username, String password) {
        if (!USERNAME.matcher(username).matches()) {
            throw new IllegalArgumentException("Use de 3 a 40 caracteres: a-z, 0-9, ponto, hífen ou sublinhado.");
        }
        if (password.isBlank() || password.codePointCount(0, password.length()) < 15 || !Passwords.fitsBcrypt(password)) {
            throw new IllegalArgumentException("A senha deve ter pelo menos 15 caracteres e até 72 bytes UTF-8.");
        }
    }
}
