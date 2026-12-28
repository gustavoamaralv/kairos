package br.com.kairos.habit;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record HabitView(long id, String name, String description, String category, LocalTime scheduledTime,
                 Integer durationMinutes, LocalDate startDate, HabitStatus status, Frequency frequency,
                 List<Integer> weekdays) {
}