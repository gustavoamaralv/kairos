package br.com.kairos.goal;

import java.math.BigDecimal;
import java.time.LocalDate;

record GoalPeriodSummary(
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal targetAmount,
        BigDecimal achievedAmount,
        BigDecimal percentage,
        boolean completed,
        int entryCount
) {
}
