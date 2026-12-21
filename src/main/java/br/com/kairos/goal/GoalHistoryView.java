package br.com.kairos.goal;

import java.time.LocalDate;
import java.util.List;

record GoalHistoryView(
        long goalId,
        String goalName,
        String unit,
        GoalFrequency frequency,
        GoalStatus status,
        LocalDate startDate,
        LocalDate archivedAt,
        LocalDate today,
        List<GoalPeriodSummary> periods,
        List<GoalEntryView> entries
) {
}
