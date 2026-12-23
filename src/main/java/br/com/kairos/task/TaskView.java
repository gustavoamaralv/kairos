package br.com.kairos.task;

import br.com.kairos.activity.ActivityState;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

record TaskView(long id, String title, String notes, LocalDate scheduledDate, LocalTime scheduledTime, Integer durationMinutes,
                boolean completed, ActivityState state, Instant completedAt, Punctuality punctuality) {
    enum Punctuality { EARLY, ON_TIME, LATE }
}
