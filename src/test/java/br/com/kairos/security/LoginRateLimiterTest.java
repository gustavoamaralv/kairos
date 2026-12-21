package br.com.kairos.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoginRateLimiterTest {
    @Test
    void bloqueiaDepoisDoLimiteEReabreAoExpirar() {
        Clock clock = mock(Clock.class);
        var now = new AtomicLong();
        when(clock.millis()).thenAnswer(invocation -> now.get());
        var limiter = new LoginRateLimiter(clock);
        for (int i = 0; i < 8; i++) {
            assertThat(limiter.reserve("192.0.2.1", "conta.alfa")).isZero();
        }
        assertThat(limiter.reserve("192.0.2.1", "  conta.alfa ")).isEqualTo(300);
        assertThat(limiter.reserve("192.0.2.2", "conta.alfa")).isZero();
        assertThat(limiter.reserve("192.0.2.1", "conta.beta")).isZero();
        now.set(Duration.ofMinutes(5).toMillis() - 1);
        assertThat(limiter.reserve("192.0.2.1", "conta.alfa")).isEqualTo(1);
        now.incrementAndGet();
        assertThat(limiter.reserve("192.0.2.1", "conta.alfa")).isZero();
    }

    @Test
    void bloqueiaTentativasDistribuidasEReabreSemEstenderJanela() {
        Clock clock = mock(Clock.class);
        when(clock.millis()).thenReturn(0L);
        var limiter = new LoginRateLimiter(clock);
        for (int i = 1; i <= 12; i++) {
            assertThat(limiter.reserve("192.0.2." + i, "conta.alfa")).isZero();
        }
        assertThat(limiter.reserve("192.0.2.13", "conta.alfa")).isEqualTo(60);
        assertThat(limiter.reserve("192.0.2.13", "conta.beta")).isZero();
        when(clock.millis()).thenReturn(59_999L);
        assertThat(limiter.reserve("192.0.2.13", "conta.alfa")).isEqualTo(1);
        when(clock.millis()).thenReturn(60_000L);
        assertThat(limiter.reserve("192.0.2.13", "conta.alfa")).isZero();
    }

    @Test
    void limitaOrigemMesmoComNomesDiferentesOuInvalidos() {
        var limiter = new LoginRateLimiter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        assertThat(limiter.reserve("192.0.2.1", null)).isZero();
        for (int i = 1; i < 30; i++) {
            assertThat(limiter.reserve("192.0.2.1", "conta." + i)).isZero();
        }
        assertThat(limiter.reserve("192.0.2.1", "conta.outra")).isEqualTo(300);
        assertThat(limiter.reserve("192.0.2.2", "conta.outra")).isZero();
    }

    @Test
    void limitaMemoriaSemLiberarEnderecosJaRastreados() {
        var limiter = new LoginRateLimiter(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
        for (int i = 0; i < 4096; i++) {
            assertThat(limiter.reserve("2001:db8::" + Integer.toHexString(i), null)).isZero();
        }
        assertThat(limiter.reserve("2001:db8::ffff", null)).isEqualTo(300);
        assertThat(limiter.reserve("2001:db8::1", null)).isZero();
    }
}
