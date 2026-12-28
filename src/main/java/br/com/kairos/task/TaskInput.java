package br.com.kairos.task;

import br.com.kairos.activity.ScheduleHistory.Programming;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record TaskInput(
        @NotBlank(message = "Informe o nome da tarefa.")
        @Pattern(regexp = "[^\\x00]*", message = "O nome contém um caractere inválido.")
        @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String title,
        @Pattern(regexp = "[^\\x00]*", message = "As anotações contêm um caractere inválido.")
        @Size(max = 1000, message = "As anotações devem ter até 1.000 caracteres.") String notes,
        @Pattern(regexp = "[^\\x00]*", message = "A categoria contém um caractere inválido.")
        @Size(max = 40, message = "A categoria deve ter até 40 caracteres.") String category,
        LocalDate scheduledDate, LocalTime scheduledTime,
        @Min(value = 1, message = "A duração mínima é de 1 minuto.")
        @Max(value = 1440, message = "A duração máxima é de 1.440 minutos.") Integer durationMinutes,
        @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String observation, Programming expectedSchedule,
        String recurrenceFrequency, List<Integer> recurrenceWeekdays
) {
    public TaskInput(String title, String notes, String category, LocalDate scheduledDate, LocalTime scheduledTime,
                     Integer durationMinutes, String observation, Programming expectedSchedule) {
        this(title, notes, category, scheduledDate, scheduledTime, durationMinutes, observation, expectedSchedule,
                "ONCE", null);
    }

    public String normalizedRecurrenceFrequency() {
        if (recurrenceFrequency == null || recurrenceFrequency.isBlank()) {
            return "ONCE";
        }
        return recurrenceFrequency.strip().toUpperCase();
    }

    @AssertTrue(message = "Informe o horário com precisão de minutos.")
    public boolean isMinutePrecision() {
        return scheduledTime == null || (scheduledTime.getSecond() == 0 && scheduledTime.getNano() == 0);
    }

    @AssertTrue(message = "A recorrência da tarefa deve ser ONCE, DAILY ou WEEKLY (com dias de 1 a 7).")
    public boolean isRecurrenceValid() {
        String freq = normalizedRecurrenceFrequency();
        if ("ONCE".equals(freq) || "DAILY".equals(freq)) {
            return true;
        }
        if ("WEEKLY".equals(freq)) {
            return recurrenceWeekdays != null && !recurrenceWeekdays.isEmpty()
                    && recurrenceWeekdays.stream().allMatch(d -> d != null && d >= 1 && d <= 7);
        }
        return false;
    }
}
