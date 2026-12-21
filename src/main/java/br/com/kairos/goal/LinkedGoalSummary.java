package br.com.kairos.goal;

import java.math.BigDecimal;

public record LinkedGoalSummary(
        long goalId,
        String goalName,
        String unit,
        ExerciseGoalMetric metric,
        BigDecimal contributedAmount
) {
}
