package br.com.kairos.goal;

import java.math.BigDecimal;
import java.time.LocalDate;

record GoalView(
        long id,
        String name,
        String description,
        String category,
        String unit,
        GoalFrequency frequency,
        LocalDate startDate,
        GoalStatus status,
        LocalDate archivedAt,
        ExerciseGoalMetric exerciseCompatibility,
        LocalDate referenceDate,
        LocalDate today,
        boolean startedInPeriod,
        GoalPeriodSummary currentPeriod,
        BigDecimal configuredTargetAmount,
        BigDecimal nextTargetAmount,
        LocalDate nextTargetEffectiveFrom
) {
}
