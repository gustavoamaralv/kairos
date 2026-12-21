package br.com.kairos.task;

import java.time.LocalTime;

record TaskView(long id, String title, String notes, LocalTime scheduledTime, Integer durationMinutes,
                boolean completed) {
}
