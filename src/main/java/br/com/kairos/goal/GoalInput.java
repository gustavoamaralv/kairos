package br.com.kairos.goal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

record GoalInput(
        @NotBlank(message = "Informe o nome da meta.")
        @Pattern(regexp = "[^\\x00]*", message = "O nome contém um caractere inválido.")
        @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String name,
        @Pattern(regexp = "[^\\x00]*", message = "A descrição contém um caractere inválido.")
        @Size(max = 1000, message = "A descrição deve ter até 1.000 caracteres.") String description,
        @Pattern(regexp = "[^\\x00]*", message = "A categoria contém um caractere inválido.")
        @Size(max = 40, message = "A categoria deve ter até 40 caracteres.") String category,
        @NotNull(message = "Informe a quantidade-alvo.")
        @DecimalMin(value = "0.01", message = "A quantidade-alvo deve ser maior que zero.")
        @DecimalMax(value = "99999999.99", message = "A quantidade-alvo excede o limite permitido.")
        @Digits(integer = 8, fraction = 2, message = "Informe a quantidade-alvo com até duas casas decimais.")
        BigDecimal targetAmount,
        @NotBlank(message = "Informe a unidade de medida.")
        @Pattern(regexp = "[^\\x00]*", message = "A unidade contém um caractere inválido.")
        @Size(max = 30, message = "A unidade deve ter até 30 caracteres.") String unit,
        @NotNull(message = "Informe a frequência da meta.") GoalFrequency frequency,
        @NotNull(message = "Informe a data de início.") LocalDate startDate
) {
}
