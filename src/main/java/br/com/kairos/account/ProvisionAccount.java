package br.com.kairos.account;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.Console;
import java.util.Arrays;

@Component
@Profile("provision")
class ProvisionAccount implements CommandLineRunner {
    private final AccountService accounts;

    ProvisionAccount(AccountService accounts) {
        this.accounts = accounts;
    }

    @Override
    public void run(String... args) {
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("Execute a operação em um terminal interativo.");
        }

        String username = console.readLine("Nome de usuário: ");
        char[] password = console.readPassword("Senha: ");
        char[] confirmation = console.readPassword("Confirme a senha: ");
        try {
            if (username == null || password == null || !Arrays.equals(password, confirmation)) {
                throw new IllegalArgumentException("Operação cancelada ou confirmação divergente.");
            }
            if (Arrays.asList(args).contains("--rotate-password")) {
                accounts.rotatePassword(username.strip(), new String(password));
                console.printf("Senha substituída.%n");
            } else {
                accounts.provision(username.strip(), new String(password));
                console.printf("Conta provisionada.%n");
            }
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}
