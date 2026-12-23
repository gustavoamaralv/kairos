package br.com.kairos.habit;

import br.com.kairos.activity.ActivityState;
import java.time.LocalDate;
import java.time.LocalTime;

record HistoryEntry(LocalDate date, ActivityState state, boolean scheduled, LocalDate occurrenceDate,
                    LocalTime scheduledTime, Integer durationMinutes) {
}
