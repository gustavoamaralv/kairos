package br.com.kairos.goal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

record GoalEntryView(
        long id,
        long goalId,
        LocalDate entryDate,
        BigDecimal amount,
        String notes,
        GoalEntrySource source,
        Long exerciseId,
        Instant recordedAt
) {
    static GoalEntryView from(GoalEntry entry) {
        return new GoalEntryView(
                entry.id(),
                entry.goalId(),
                entry.entryDate(),
                GoalPeriod.displayAmount(entry.amount()),
                entry.notes(),
                entry.source(),
                entry.exerciseId(),
                entry.recordedAt()
        );
    }
}
