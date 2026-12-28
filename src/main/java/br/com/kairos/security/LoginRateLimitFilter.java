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
    private final RequestMatcher register = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/register");
    private final RequestMatcher resend = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/resend-verification");
    private final RequestMatcher forgot = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/forgot-password");
    private final RequestMatcher verify = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/verify-email");
    private final RequestMatcher reset = PathPatternRequestMatcher.withDefaults().matcher(POST, "/api/auth/reset-password");
    private final LoginRateLimiter limiter;
    private final Semaphore authenticationSlots = new Semaphore(4);

    LoginRateLimitFilter(LoginRateLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        boolean isLogin = login.matches(request);
        boolean isRegisterOrResend = !isLogin && (register.matches(request) || resend.matches(request) || forgot.matches(request));
        boolean isVerify = !isLogin && !isRegisterOrResend && (verify.matches(request) || reset.matches(request));
        if (!isLogin && !isRegisterOrResend && !isVerify) {
            chain.doFilter(request, response);
            return;
        }
        if (!authenticationSlots.tryAcquire()) {
            reject(response, 1);
            return;
        }
        try {
            String origin = request.getRemoteAddr();
            long retryAfter = isLogin
                    ? limiter.reserve(origin, request.getParameter("username"))
                    : isRegisterOrResend
                    ? limiter.reserveRegistration(origin)
                    : limiter.reserveVerification(origin);
            if (retryAfter > 0) {
                reject(response, retryAfter);
                return;
            }
            chain.doFilter(request, response);
        } finally {
            authenticationSlots.release();
        }
    }

    private static void reject(HttpServletResponse response, long retryAfter) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", Long.toString(retryAfter));
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/problem+json");
        response.getWriter().write("{\"status\":429,\"detail\":\"Muitas tentativas. Aguarde antes de tentar novamente.\"}");
    }
}
