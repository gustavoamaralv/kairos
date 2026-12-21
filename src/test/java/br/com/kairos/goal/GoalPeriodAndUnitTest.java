package br.com.kairos.goal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class GoalPeriodAndUnitTest {
    @Test
    void calculaPeriodosDiarioSemanalSegundaADomingoEMensal() {
        // 2026-12-23 é quarta-feira; semana vai de segunda 21/12 a domingo 27/12.
        LocalDate wednesday = LocalDate.of(2026, 12, 23);
        assertThat(GoalPeriod.startOf(wednesday, GoalFrequency.DAILY)).isEqualTo(wednesday);
        assertThat(GoalPeriod.endOf(wednesday, GoalFrequency.DAILY)).isEqualTo(wednesday);
        assertThat(GoalPeriod.nextStart(wednesday, GoalFrequency.DAILY)).isEqualTo(LocalDate.of(2026, 12, 24));

        LocalDate weekStart = GoalPeriod.startOf(wednesday, GoalFrequency.WEEKLY);
        assertThat(weekStart).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(GoalPeriod.endOf(weekStart, GoalFrequency.WEEKLY)).isEqualTo(LocalDate.of(2026, 12, 27));
        assertThat(GoalPeriod.nextStart(wednesday, GoalFrequency.WEEKLY)).isEqualTo(LocalDate.of(2026, 12, 28));

        // Domingo 27/12 ainda pertence à semana iniciada na segunda 21/12.
        LocalDate sunday = LocalDate.of(2026, 12, 27);
        assertThat(GoalPeriod.startOf(sunday, GoalFrequency.WEEKLY)).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(GoalPeriod.nextStart(sunday, GoalFrequency.WEEKLY)).isEqualTo(LocalDate.of(2026, 12, 28));

        LocalDate monthStart = GoalPeriod.startOf(wednesday, GoalFrequency.MONTHLY);
        assertThat(monthStart).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(GoalPeriod.endOf(monthStart, GoalFrequency.MONTHLY)).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(GoalPeriod.nextStart(wednesday, GoalFrequency.MONTHLY)).isEqualTo(LocalDate.of(2027, 1, 1));

        // Fevereiro de ano não bissexto.
        LocalDate feb = LocalDate.of(2026, 2, 10);
        LocalDate febStart = GoalPeriod.startOf(feb, GoalFrequency.MONTHLY);
        assertThat(GoalPeriod.endOf(febStart, GoalFrequency.MONTHLY)).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void calculaPercentualComBigDecimalEPermiteAcimaDeCemPorCento() {
        assertThat(GoalPeriod.percentage(new BigDecimal("1.50"), new BigDecimal("1.00")))
                .isEqualByComparingTo("150.0");
        assertThat(GoalPeriod.percentage(new BigDecimal("0.30"), new BigDecimal("0.10")))
                .isEqualByComparingTo("300.0");
        // 3 sessões de 20 minutos em horas (0.3333 * 3 = 0.9999 / 1.00 -> 100.0%)
        BigDecimal threeTwentyMin = ExerciseGoalMetric.HOURS.amountForExercise(20).multiply(BigDecimal.valueOf(3));
        assertThat(GoalPeriod.displayAmount(threeTwentyMin)).isEqualByComparingTo("1.00");
        assertThat(GoalPeriod.percentage(threeTwentyMin, BigDecimal.ONE)).isEqualByComparingTo("100.0");
    }

    @Test
    void classificaEValidaCompatibilidadeDeUnidades() {
        assertThat(ExerciseGoalMetric.classify("minutos")).isEqualTo(ExerciseGoalMetric.MINUTES);
        assertThat(ExerciseGoalMetric.classify("Min")).isEqualTo(ExerciseGoalMetric.MINUTES);
        assertThat(ExerciseGoalMetric.classify("horas")).isEqualTo(ExerciseGoalMetric.HOURS);
        assertThat(ExerciseGoalMetric.classify("Sessões")).isEqualTo(ExerciseGoalMetric.SESSIONS);
        assertThat(ExerciseGoalMetric.classify("treinos")).isEqualTo(ExerciseGoalMetric.SESSIONS);
        assertThat(ExerciseGoalMetric.classify("páginas")).isEqualTo(ExerciseGoalMetric.NONE);

        assertThat(ExerciseGoalMetric.areCompatible("hora", "horas")).isTrue();
        assertThat(ExerciseGoalMetric.areCompatible("min", "minutos")).isTrue();
        assertThat(ExerciseGoalMetric.areCompatible("sessão", "treinos")).isTrue();
        assertThat(ExerciseGoalMetric.areCompatible("Página", "páginas")).isTrue();

        assertThat(ExerciseGoalMetric.areCompatible("horas", "minutos")).isFalse();
        assertThat(ExerciseGoalMetric.areCompatible("horas", "páginas")).isFalse();
        assertThat(ExerciseGoalMetric.areCompatible("páginas", "candidaturas")).isFalse();

        assertThat(ExerciseGoalMetric.MINUTES.amountForExercise(45)).isEqualByComparingTo("45");
        assertThat(ExerciseGoalMetric.HOURS.amountForExercise(90)).isEqualByComparingTo("1.50");
        assertThat(ExerciseGoalMetric.SESSIONS.amountForExercise(45)).isEqualByComparingTo("1");
    }
}
