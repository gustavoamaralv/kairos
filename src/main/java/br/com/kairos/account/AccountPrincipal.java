package br.com.kairos.account;

import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

public final class AccountPrincipal extends User {
    private final long accountId;

    AccountPrincipal(Account account) {
        super(account.username(), account.passwordHash(), AuthorityUtils.createAuthorityList("ROLE_USER"));
        this.accountId = account.id();
    }

    public long accountId() {
        return accountId;
    }
}
