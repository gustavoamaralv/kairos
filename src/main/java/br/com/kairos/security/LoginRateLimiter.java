package br.com.kairos.security;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

final class LoginRateLimiter {
    private static final int ATTEMPTS = 10;
    private static final int MAX_ADDRESSES = 1_024;
    private static final long WINDOW_MILLIS = Duration.ofMinutes(5).toMillis();

    private final Clock clock;
    private final Map<String, Window> windows = new HashMap<>();

    LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    synchronized long reserve(String address) {
        long now = clock.millis();
        Window window = windows.get(address);
        if (window == null || window.expiresAt() <= now) {
            windows.values().removeIf(existing -> existing.expiresAt() <= now);
            if (windows.size() >= MAX_ADDRESSES) {
                return WINDOW_MILLIS / 1000;
            }
            window = new Window(0, now + WINDOW_MILLIS);
        }
        if (window.attempts() >= ATTEMPTS) {
            return Math.ceilDiv(window.expiresAt() - now, 1000);
        }
        windows.put(address, new Window(window.attempts() + 1, window.expiresAt()));
        return 0;
    }

    private record Window(int attempts, long expiresAt) {
    }
}
