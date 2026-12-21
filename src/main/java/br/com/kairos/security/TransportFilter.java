package br.com.kairos.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;

final class TransportFilter extends OncePerRequestFilter {
    private final boolean hosting;

    TransportFilter(boolean hosting) {
        this.hosting = hosting;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean allowed = request.isSecure() || (!hosting
                && InetAddress.getByName(request.getLocalAddr()).isLoopbackAddress()
                && InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress());
        if (!allowed) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
