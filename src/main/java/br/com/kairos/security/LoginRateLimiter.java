package br.com.kairos.security;

import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.SequencedMap;

final class LoginRateLimiter {
    private static final Duration ORIGIN_WINDOW = Duration.ofMinutes(5);
    private static final int MAX_ORIGINS = 4_096;
    private static final int ORIGIN_ATTEMPTS = 30;

    private final Clock clock;
    private final Windows<String> origins = new Windows<>(ORIGIN_ATTEMPTS, MAX_ORIGINS, ORIGIN_WINDOW);
    private final Windows<String> accounts = new Windows<>(12, 32_768, Duration.ofMinutes(1));
    private final Windows<AccountOrigin> pairs = new Windows<>(8, MAX_ORIGINS * ORIGIN_ATTEMPTS, ORIGIN_WINDOW);

    LoginRateLimiter(Clock clock) {
        this.clock = clock;
    }

    synchronized long reserve(String origin, String username) {
        long now = clock.millis();
        long retryAfter = origins.retryAfter(origin, now);
        // Match the trim performed by Spring Security's form login.
        String account = username == null ? "" : username.trim();
        if (account.length() < 3 || account.length() > 40) {
            if (retryAfter == 0) {
                origins.record(origin, now);
            }
            return retryAfter;
        }
        var pair = new AccountOrigin(origin, account);
        retryAfter = Math.max(retryAfter, accounts.retryAfter(account, now));
        retryAfter = Math.max(retryAfter, pairs.retryAfter(pair, now));
        if (retryAfter == 0) {
            origins.record(origin, now);
            accounts.record(account, now);
            pairs.record(pair, now);
        }
        return retryAfter;
    }

    private static final class Windows<K> {
        private final SequencedMap<K, Window> windows = new LinkedHashMap<>();
        private final int attempts;
        private final int capacity;
        private final long durationMillis;

        private Windows(int attempts, int capacity, Duration duration) {
            this.attempts = attempts;
            this.capacity = capacity;
            this.durationMillis = duration.toMillis();
        }

        private long retryAfter(K key, long now) {
            while (!windows.isEmpty() && windows.firstEntry().getValue().expiresAt() <= now) {
                windows.pollFirstEntry();
            }
            Window window = windows.get(key);
            if (window == null && windows.size() >= capacity) {
                window = windows.firstEntry().getValue();
            } else if (window == null || window.attempts() < attempts) {
                return 0;
            }
            return Math.ceilDiv(window.expiresAt() - now, 1000);
        }

        private void record(K key, long now) {
            Window window = windows.getOrDefault(key, new Window(0, now + durationMillis));
            windows.put(key, new Window(window.attempts() + 1, window.expiresAt()));
        }
    }

    private record AccountOrigin(String origin, String account) {
    }

    private record Window(int attempts, long expiresAt) {
    }
}
