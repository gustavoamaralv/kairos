package br.com.kairos.goal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

record GoalEntryInput(
        @NotNull(message = "Informe a data do registro.") LocalDate entryDate,
        @NotNull(message = "Informe a quantidade realizada.")
        @DecimalMin(value = "0.01", message = "A quantidade deve ser maior que zero.")
        @DecimalMax(value = "99999999.99", message = "A quantidade excede o limite permitido.")
        @Digits(integer = 8, fraction = 2, message = "Informe a quantidade com até duas casas decimais.")
        BigDecimal amount,
        @Pattern(regexp = "[^\\x00]*", message = "As anotações contêm um caractere inválido.")
        @Size(max = 500, message = "As anotações devem ter até 500 caracteres.") String notes
) {
}
