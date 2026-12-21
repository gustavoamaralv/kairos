package br.com.kairos.habit;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleRuleTest {
    @Test
    void mascaraDeDiasCobreSegundaADomingoSemDuplicidade() {
        int mask = Weekdays.mask(List.of(1, 3, 5, 3));
        assertThat(Weekdays.days(mask)).containsExactly(1, 3, 5);
        assertThat(Weekdays.includes(mask, DayOfWeek.MONDAY)).isTrue();
        assertThat(Weekdays.includes(mask, DayOfWeek.TUESDAY)).isFalse();
        assertThat(Weekdays.includes(mask, DayOfWeek.WEDNESDAY)).isTrue();
        assertThat(Weekdays.includes(mask, DayOfWeek.FRIDAY)).isTrue();
        assertThat(Weekdays.includes(mask, DayOfWeek.SUNDAY)).isFalse();
        assertThat(Weekdays.days(Weekdays.ALL)).containsExactly(1, 2, 3, 4, 5, 6, 7);
    }

    @Test
    void naoProgramaAntesDaDataDeInicioEPreservaLinhaDoTempo() {
        LocalDate start = LocalDate.of(2026, 12, 14); // segunda
        int monWedFri = Weekdays.mask(List.of(1, 3, 5));
        List<HabitSchedule> timeline = List.of(
                new HabitSchedule(1L, start, Weekdays.ALL, true),
                new HabitSchedule(1L, LocalDate.of(2026, 12, 16), monWedFri, true),
                new HabitSchedule(1L, LocalDate.of(2026, 12, 18), monWedFri, false),
                new HabitSchedule(1L, LocalDate.of(2026, 12, 21), monWedFri, true)
        );

        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 13), start, timeline)).isFalse();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 14), start, timeline)).isTrue();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 15), start, timeline)).isTrue();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 16), start, timeline)).isTrue();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 17), start, timeline)).isFalse();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 18), start, timeline)).isFalse();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 21), start, timeline)).isTrue();
        assertThat(ScheduleRule.latest(timeline).effectiveFrom()).isEqualTo(LocalDate.of(2026, 12, 21));
    }

    @Test
    void mudancaFuturaPreservaProgramacaoAteODiaAtualERefleteNovaRecorrenciaEmLatest() {
        LocalDate today = LocalDate.of(2026, 12, 21); // segunda
        int tueThu = Weekdays.mask(List.of(2, 4));
        List<HabitSchedule> timeline = List.of(
                new HabitSchedule(1L, today, Weekdays.ALL, true),
                new HabitSchedule(1L, today.plusDays(1), tueThu, true)
        );

        assertThat(ScheduleRule.isScheduled(today, today, timeline)).isTrue();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 22), today, timeline)).isTrue();
        assertThat(ScheduleRule.isScheduled(LocalDate.of(2026, 12, 23), today, timeline)).isFalse();
        assertThat(ScheduleRule.latest(timeline).weekdaysMask()).isEqualTo(tueThu);
    }
}
