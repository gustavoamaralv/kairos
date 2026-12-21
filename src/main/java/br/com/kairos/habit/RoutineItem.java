package br.com.kairos.habit;

import java.time.LocalTime;

/** Uma ocorrência de hábito em uma data. {@code scheduled} é falso quando só existe um registro de realização. */
record RoutineItem(long habitId, String name, String description, String category, LocalTime scheduledTime,
                   Integer durationMinutes, OccurrenceState state, boolean scheduled, HabitStatus habitStatus) {
}
