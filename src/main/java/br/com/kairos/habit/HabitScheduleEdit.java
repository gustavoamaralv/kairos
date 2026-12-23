package br.com.kairos.habit;

import br.com.kairos.activity.ScheduleHistory.Programming;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

record HabitScheduleEdit(
        @NotNull Scope scope,
        @NotNull LocalDate selectedDate,
        LocalDate effectiveDate,
        LocalTime scheduledTime,
        @Min(1) @Max(1440) Integer durationMinutes,
        Frequency frequency,
        List<Integer> weekdays,
        Boolean confirmed,
        @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String observation, Programming expectedSchedule,
        @Size(max = 120, message = "O nome deve ter até 120 caracteres.")
        @Pattern(regexp = "[^\\x00]*", message = "O nome contém um caractere inválido.") String name,
        @Size(max = 1000, message = "A descrição deve ter até 1.000 caracteres.")
        @Pattern(regexp = "[^\\x00]*", message = "A descrição contém um caractere inválido.") String description,
        @Size(max = 40, message = "A categoria deve ter até 40 caracteres.")
        @Pattern(regexp = "[^\\x00]*", message = "A categoria contém um caractere inválido.") String category
) {
    enum Scope { ONLY_THIS, THIS_AND_FOLLOWING, ALL }

    @AssertTrue(message = "Confira os campos do escopo selecionado e confirme quando necessário.")
    public boolean isValidScope() {
        if (scheduledTime != null && (scheduledTime.getSecond() != 0 || scheduledTime.getNano() != 0)) {
            return false;
        }
        if (name != null && name.isBlank()) {
            return false;
        }
        if (scope == Scope.ONLY_THIS) {
            return name == null && description == null && category == null
                    && effectiveDate != null && frequency == null && (weekdays == null || weekdays.isEmpty());
        }
        if (effectiveDate != null || frequency == null || (scope == Scope.ALL && !Boolean.TRUE.equals(confirmed))) {
            return false;
        }
        if (frequency == Frequency.DAILY) {
            return weekdays == null || weekdays.isEmpty();
        }
        return weekdays != null && !weekdays.isEmpty()
                && weekdays.stream().allMatch(day -> day != null && day >= 1 && day <= 7);
    }

    int weekdaysMask() {
        return frequency == Frequency.DAILY ? Weekdays.ALL : Weekdays.mask(weekdays);
    }
}
