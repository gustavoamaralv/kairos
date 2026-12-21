package br.com.kairos.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginRateLimiterTest {
    @Test
    void bloqueiaDepoisDoLimiteEReabreAoExpirar() {
        Clock clock = mock(Clock.class);
        when(clock.millis()).thenReturn(0L);
        var limiter = new LoginRateLimiter(clock);
        for (int i = 0; i < 10; i++) {
            assertThat(limiter.reserve("192.0.2.1")).isZero();
        }
        assertThat(limiter.reserve("192.0.2.1")).isEqualTo(300);
        assertThat(limiter.reserve("192.0.2.2")).isZero();
        when(clock.millis()).thenReturn(Duration.ofMinutes(5).toMillis() - 1);
        assertThat(limiter.reserve("192.0.2.1")).isEqualTo(1);
        when(clock.millis()).thenReturn(Duration.ofMinutes(5).toMillis());
        assertThat(limiter.reserve("192.0.2.1")).isZero();
    }

    @Test
    void limitaMemoriaSemLiberarEnderecosJaRastreados() {
        var limiter = new LoginRateLimiter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int i = 0; i < 1024; i++) {
            assertThat(limiter.reserve("2001:db8::" + Integer.toHexString(i))).isZero();
        }
        assertThat(limiter.reserve("2001:db8::ffff")).isEqualTo(300);
        assertThat(limiter.reserve("2001:db8::1")).isZero();
    }
}
