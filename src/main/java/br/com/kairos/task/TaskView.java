package br.com.kairos.task;

import br.com.kairos.activity.ActivityState;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record TaskView(long id, String title, String notes, String category, String observation,
                LocalDate scheduledDate, LocalTime scheduledTime, Integer durationMinutes,
                boolean completed, ActivityState state, Instant completedAt, Punctuality punctuality,
                String recurrenceFrequency, List<Integer> recurrenceWeekdays, Long recurrenceSeriesId) {
    public enum Punctuality { EARLY, ON_TIME, LATE }
}
