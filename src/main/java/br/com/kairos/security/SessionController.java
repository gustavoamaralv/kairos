package br.com.kairos.security;

import br.com.kairos.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class SessionController {
    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken csrf) {
        return new CsrfResponse(csrf.getHeaderName(), csrf.getToken());
    }

    @GetMapping("/session")
    SessionResponse session(@AuthenticationPrincipal AccountPrincipal principal) {
        return new SessionResponse(principal.getUsername());
    }

    record CsrfResponse(String headerName, String token) {
    }

    record SessionResponse(String username) {
    }
}
