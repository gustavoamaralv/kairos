package br.com.kairos.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import static org.springframework.http.HttpMethod.POST;

final class LoginRateLimitFilter extends OncePerRequestFilter {
    private final RequestMatcher login = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/login");
    private final LoginRateLimiter limiter;

    LoginRateLimitFilter(LoginRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (login.matches(request)) {
            long retryAfter = limiter.reserve(request.getRemoteAddr());
            if (retryAfter > 0) {
                response.setStatus(429);
                response.setHeader("Retry-After", Long.toString(retryAfter));
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
