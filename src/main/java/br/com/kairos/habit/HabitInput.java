package br.com.kairos.habit;

import br.com.kairos.activity.ScheduleHistory.Programming;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

public record HabitInput(
        @NotBlank(message = "Informe o nome do hábito.")
        @Pattern(regexp = "[^\\x00]*", message = "O nome contém um caractere inválido.")
        @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String name,
        @Pattern(regexp = "[^\\x00]*", message = "A descrição contém um caractere inválido.")
        @Size(max = 1000, message = "A descrição deve ter até 1.000 caracteres.") String description,
        @Pattern(regexp = "[^\\x00]*", message = "A categoria contém um caractere inválido.")
        @Size(max = 40, message = "A categoria deve ter até 40 caracteres.") String category,
        LocalTime scheduledTime,
        @Min(value = 1, message = "A duração mínima é de 1 minuto.")
        @Max(value = 1440, message = "A duração máxima é de 1.440 minutos.") Integer durationMinutes,
        @NotNull(message = "Informe a data de início.") LocalDate startDate,
        @NotNull(message = "Informe a frequência.") Frequency frequency,
        List<Integer> weekdays,
        @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String observation, Programming expectedSchedule
) {
    @AssertTrue(message = "Informe o horário com precisão de minutos.")
    public boolean isMinutePrecision() {
        return scheduledTime == null || (scheduledTime.getSecond() == 0 && scheduledTime.getNano() == 0);
    }

    @AssertTrue(message = "Na frequência semanal, escolha ao menos um dia da semana de 1 (segunda) a 7 (domingo). "
            + "Na frequência diária, não informe dias.")
    public boolean isWeekdaysConsistent() {
        if (frequency == null) {
            return true;
        }
        boolean none = weekdays == null || weekdays.isEmpty();
        if (frequency == Frequency.DAILY) {
            return none;
        }
        return !none && weekdays.stream().allMatch(day -> day != null && day >= 1 && day <= 7);
    }

    /** Máscara efetiva. Chamar somente após a validação. */
    int weekdaysMask() {
        return frequency == Frequency.DAILY ? Weekdays.ALL
                : Weekdays.mask(weekdays.stream().filter(Objects::nonNull).toList());
    }
}