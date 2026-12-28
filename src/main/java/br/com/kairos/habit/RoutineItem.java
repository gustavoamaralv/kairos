package br.com.kairos.habit;

import br.com.kairos.activity.ActivityState;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/** Uma ocorrência de hábito em uma data. {@code scheduled} indica presença na recorrência. */
public record RoutineItem(long habitId, String name, String description, String category, String observation,
                   LocalTime scheduledTime, Integer durationMinutes, ActivityState state, boolean scheduled,
                   HabitStatus habitStatus, LocalDate occurrenceDate, Instant completedAt, boolean completedEarly) {
}
