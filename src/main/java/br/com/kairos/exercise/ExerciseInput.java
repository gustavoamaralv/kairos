package br.com.kairos.exercise;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

record ExerciseInput(
        @NotBlank(message = "Informe o tipo de exercício.")
        @Pattern(regexp = "[^\\x00]*", message = "O tipo de exercício contém um caractere inválido.")
        @Size(max = 80, message = "O tipo de exercício deve ter até 80 caracteres.") String exerciseType,
        @Pattern(regexp = "[^\\x00]*", message = "A categoria contém um caractere inválido.")
        @Size(max = 40, message = "A categoria deve ter até 40 caracteres.") String category,
        @NotNull(message = "Informe a data do exercício.") LocalDate exerciseDate,
        @NotNull(message = "Informe a duração em minutos.")
        @Min(value = 1, message = "A duração mínima é de 1 minuto.")
        @Max(value = 1440, message = "A duração máxima é de 1.440 minutos.") Integer durationMinutes,
        @Pattern(regexp = "[^\\x00]*", message = "As anotações contêm um caractere inválido.")
        @Size(max = 1000, message = "As anotações devem ter até 1.000 caracteres.") String notes,
        @Size(max = 20, message = "É possível vincular até 20 metas por exercício.") List<Long> linkedGoalIds
) {
}
