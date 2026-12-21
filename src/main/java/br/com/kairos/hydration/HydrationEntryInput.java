package br.com.kairos.hydration;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

record HydrationEntryInput(
        @NotNull(message = "Informe a data do registro.") LocalDate date,
        @NotNull(message = "Informe a quantidade em mililitros.")
        @Min(value = 1, message = "A quantidade deve ser maior que zero.")
        @Max(value = 20000, message = "A quantidade máxima por registro é de 20.000 ml.")
        Integer amountMl
) {
}
