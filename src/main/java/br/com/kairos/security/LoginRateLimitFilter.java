package br.com.kairos.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.Semaphore;

import static org.springframework.http.HttpMethod.POST;

final class LoginRateLimitFilter extends OncePerRequestFilter {
    private final RequestMatcher login = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/login");
    private final LoginRateLimiter limiter;
    private final Semaphore authenticationSlots = new Semaphore(4);

    LoginRateLimitFilter(LoginRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!login.matches(request)) {
            chain.doFilter(request, response);
            return;
        }
        if (!authenticationSlots.tryAcquire()) {
            reject(response, 1);
            return;
        }
        try {
            long retryAfter = limiter.reserve(request.getRemoteAddr(), request.getParameter("username"));
            if (retryAfter > 0) {
                reject(response, retryAfter);
                return;
            }
            chain.doFilter(request, response);
        } finally {
            authenticationSlots.release();
        }
    }

    private static void reject(HttpServletResponse response, long retryAfter) {
        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(retryAfter));
    }
}
