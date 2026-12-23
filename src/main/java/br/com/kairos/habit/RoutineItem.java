package br.com.kairos.habit;

import br.com.kairos.activity.ActivityState;
import java.time.LocalDate;
import java.time.LocalTime;

/** Uma ocorrência de hábito em uma data. {@code scheduled} indica presença na recorrência. */
record RoutineItem(long habitId, String name, String description, String category, LocalTime scheduledTime,
                   Integer durationMinutes, ActivityState state, boolean scheduled, HabitStatus habitStatus, LocalDate occurrenceDate) {
}
