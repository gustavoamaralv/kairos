package br.com.kairos.goal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Comparator;
import java.util.List;

/**
 * Regras puras de períodos (diário, semanal de segunda a domingo e mensal), alvos por período e percentuais.
 */
final class GoalPeriod {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private GoalPeriod() {
    }

    static LocalDate startOf(LocalDate date, GoalFrequency frequency) {
        return switch (frequency) {
            case DAILY -> date;
            case WEEKLY -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTHLY -> date.withDayOfMonth(1);
        };
    }

    static LocalDate endOf(LocalDate periodStart, GoalFrequency frequency) {
        return switch (frequency) {
            case DAILY -> periodStart;
            case WEEKLY -> periodStart.plusDays(6);
            case MONTHLY -> periodStart.withDayOfMonth(periodStart.lengthOfMonth());
        };
    }

    static LocalDate nextStart(LocalDate date, GoalFrequency frequency) {
        LocalDate currentStart = startOf(date, frequency);
        return switch (frequency) {
            case DAILY -> currentStart.plusDays(1);
            case WEEKLY -> currentStart.plusWeeks(1);
            case MONTHLY -> currentStart.plusMonths(1);
        };
    }

    static LocalDate previousStart(LocalDate periodStart, GoalFrequency frequency) {
        return switch (frequency) {
            case DAILY -> periodStart.minusDays(1);
            case WEEKLY -> periodStart.minusWeeks(1);
            case MONTHLY -> periodStart.minusMonths(1);
        };
    }

    static GoalTarget applicableTarget(LocalDate periodStart, List<GoalTarget> timeline) {
        return timeline.stream()
                .filter(entry -> !entry.effectiveFrom().isAfter(periodStart))
                .max(Comparator.comparing(GoalTarget::effectiveFrom))
                .orElseGet(() -> earliestTarget(timeline));
    }

    static GoalTarget latestTarget(List<GoalTarget> timeline) {
        return timeline.stream()
                .max(Comparator.comparing(GoalTarget::effectiveFrom))
                .orElseThrow(() -> new IllegalStateException("Meta sem quantidade-alvo cadastrada."));
    }

    static GoalTarget earliestTarget(List<GoalTarget> timeline) {
        return timeline.stream()
                .min(Comparator.comparing(GoalTarget::effectiveFrom))
                .orElseThrow(() -> new IllegalStateException("Meta sem quantidade-alvo cadastrada."));
    }

    /**
     * Percentual real de progresso com uma casa decimal, permitindo valores acima de 100%.
     */
    static BigDecimal percentage(BigDecimal achieved, BigDecimal target) {
        if (target == null || target.signum() <= 0 || achieved == null || achieved.signum() <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return achieved.multiply(HUNDRED).divide(target, 1, RoundingMode.HALF_UP);
    }

    /**
     * Arredonda valores exibidos para até 2 casas decimais, preservando precisão decimal de somas internas.
     */
    static BigDecimal displayAmount(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
