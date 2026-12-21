package br.com.kairos.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Relógio da aplicação. O fuso padrão do MVP é America/Sao_Paulo e pode ser trocado por
 * {@code kairos.timezone}. A data "de hoje" da rotina é sempre calculada por este relógio.
 */
@Configuration(proxyBeanMethods = false)
class TimeConfig {
    @Bean
    Clock kairosClock(@Value("${kairos.timezone:America/Sao_Paulo}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
