package br.com.kairos.exercise;

import br.com.kairos.goal.LinkedGoalSummary;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

record ExerciseView(
        long id,
        String exerciseType,
        String category,
        LocalDate exerciseDate,
        int durationMinutes,
        String notes,
        Instant recordedAt,
        List<LinkedGoalSummary> linkedGoals
) {
    static ExerciseView from(ExerciseEntry entry, List<LinkedGoalSummary> linkedGoals) {
        return new ExerciseView(
                entry.id(),
                entry.exerciseType(),
                entry.category(),
                entry.exerciseDate(),
                entry.durationMinutes(),
                entry.notes(),
                entry.recordedAt(),
                linkedGoals == null ? List.of() : linkedGoals
        );
    }
}
