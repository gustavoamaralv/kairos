package br.com.kairos.account;

public interface VerificationMailSender {
    void ensureConfigured();

    void sendVerificationCode(String recipientEmail, String code, boolean resend);
}
