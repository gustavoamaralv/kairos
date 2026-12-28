package br.com.kairos.account;

public interface VerificationMailSender {
    void ensureConfigured();

    void sendVerificationCode(String recipientEmail, String code, boolean resend);

    default void sendPasswordResetCode(String recipientEmail, String code) {
        sendVerificationCode(recipientEmail, code, false);
    }
}
