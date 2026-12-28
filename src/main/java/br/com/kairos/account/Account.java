package br.com.kairos.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "kairos_user")
class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String username;

    @Column(unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 60)
    private String passwordHash;

    @Column(nullable = false)
    private boolean emailVerified = true;

    @Column(length = 100)
    private String verificationCodeHash;

    private Instant verificationExpiresAt;

    @Column(nullable = false)
    private int verificationAttempts;

    private Instant verificationLastSentAt;

    @Column(length = 100)
    private String resetCodeHash;

    private Instant resetExpiresAt;

    @Column(nullable = false)
    private int resetAttempts;

    private Instant resetLastSentAt;

    protected Account() {
    }

    Account(String username, String passwordHash) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.emailVerified = true;
    }

    static Account pendingEmail(String email, String passwordHash) {
        Account account = new Account(email, passwordHash);
        account.email = email;
        account.emailVerified = false;
        return account;
    }

    Long id() {
        return id;
    }

    String username() {
        return username;
    }

    String email() {
        return email;
    }

    String passwordHash() {
        return passwordHash;
    }

    boolean emailVerified() {
        return emailVerified;
    }

    String verificationCodeHash() {
        return verificationCodeHash;
    }

    Instant verificationExpiresAt() {
        return verificationExpiresAt;
    }

    int verificationAttempts() {
        return verificationAttempts;
    }

    Instant verificationLastSentAt() {
        return verificationLastSentAt;
    }

    void replacePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    void startVerification(String passwordHash, String codeHash, Instant expiresAt, Instant sentAt) {
        this.passwordHash = passwordHash;
        issueVerificationCode(codeHash, expiresAt, sentAt);
    }

    void issueVerificationCode(String codeHash, Instant expiresAt, Instant sentAt) {
        this.emailVerified = false;
        this.verificationCodeHash = codeHash;
        this.verificationExpiresAt = expiresAt;
        this.verificationLastSentAt = sentAt;
        this.verificationAttempts = 0;
    }

    void recordFailedVerification(int maxAttempts) {
        this.verificationAttempts++;
        if (this.verificationAttempts >= maxAttempts) {
            this.verificationCodeHash = null;
        }
    }

    void confirmEmail() {
        this.emailVerified = true;
        this.verificationCodeHash = null;
        this.verificationExpiresAt = null;
        this.verificationAttempts = 0;
    }

    String resetCodeHash() {
        return resetCodeHash;
    }

    Instant resetExpiresAt() {
        return resetExpiresAt;
    }

    int resetAttempts() {
        return resetAttempts;
    }

    Instant resetLastSentAt() {
        return resetLastSentAt;
    }

    void issueResetCode(String codeHash, Instant expiresAt, Instant sentAt) {
        this.resetCodeHash = codeHash;
        this.resetExpiresAt = expiresAt;
        this.resetLastSentAt = sentAt;
        this.resetAttempts = 0;
    }

    void recordFailedReset(int maxAttempts) {
        this.resetAttempts++;
        if (this.resetAttempts >= maxAttempts) {
            this.resetCodeHash = null;
        }
    }

    void completePasswordReset(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.resetCodeHash = null;
        this.resetExpiresAt = null;
        this.resetAttempts = 0;
    }
}
