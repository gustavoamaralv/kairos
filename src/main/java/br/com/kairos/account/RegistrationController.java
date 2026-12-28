package br.com.kairos.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class RegistrationController {
    private final EmailVerificationService verification;

    RegistrationController(EmailVerificationService verification) {
        this.verification = verification;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        var result = verification.register(request.email(), request.password());
        return new RegistrationResponse(result.email(), result.verificationRequired());
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        if (!verification.verify(request.email(), request.code())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código inválido ou expirado.");
        }
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        verification.resend(request.email());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void forgotPassword(@Valid @RequestBody ResendVerificationRequest request) {
        verification.requestPasswordReset(request.email());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        if (!verification.resetPassword(request.email(), request.code(), request.newPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código inválido ou expirado.");
        }
    }

    record RegisterRequest(
            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "Informe um endereço de e-mail válido.")
            @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
            String email,

            @NotBlank(message = "Informe a senha.")
            @Size(min = 8, max = 72, message = "A senha deve ter pelo menos 8 caracteres.")
            @Pattern(regexp = "^(?=.*\\p{Lu})(?=.*[^\\p{L}\\p{N}\\s])[^\\u0000]*$",
                    message = "A senha precisa ter pelo menos uma letra maiúscula e um símbolo.")
            String password) {
        RegisterRequest {
            if (email != null) {
                email = email.strip();
            }
        }
    }

    record RegistrationResponse(String email, boolean verificationRequired) {
    }

    record VerifyEmailRequest(
            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "Informe um endereço de e-mail válido.")
            @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
            String email,

            @NotBlank(message = "Informe o código de verificação.")
            @Pattern(regexp = "\\d{6}", message = "O código deve conter 6 dígitos numéricos.")
            String code) {
        VerifyEmailRequest {
            if (email != null) {
                email = email.strip();
            }
            if (code != null) {
                code = code.strip();
            }
        }
    }

    record ResendVerificationRequest(
            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "Informe um endereço de e-mail válido.")
            @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
            String email) {
        ResendVerificationRequest {
            if (email != null) {
                email = email.strip();
            }
        }
    }

    record ResetPasswordRequest(
            @NotBlank(message = "Informe o e-mail.")
            @Email(message = "Informe um endereço de e-mail válido.")
            @Size(max = 254, message = "O e-mail deve ter até 254 caracteres.")
            String email,

            @NotBlank(message = "Informe o código de confirmação.")
            @Pattern(regexp = "\\d{6}", message = "O código deve conter 6 dígitos numéricos.")
            String code,

            @NotBlank(message = "Informe a nova senha.")
            @Size(min = 8, max = 72, message = "A senha deve ter pelo menos 8 caracteres.")
            @Pattern(regexp = "^(?=.*\\p{Lu})(?=.*[^\\p{L}\\p{N}\\s])[^\\u0000]*$",
                    message = "A senha precisa ter pelo menos uma letra maiúscula e um símbolo.")
            String newPassword) {
        ResetPasswordRequest {
            if (email != null) {
                email = email.strip();
            }
            if (code != null) {
                code = code.strip();
            }
        }
    }
}
