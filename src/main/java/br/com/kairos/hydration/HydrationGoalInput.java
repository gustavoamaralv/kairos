package br.com.kairos.hydration;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

record HydrationGoalInput(
        @NotNull(message = "Informe a meta diária em mililitros.")
        @Min(value = 1, message = "A meta diária deve ser maior que zero.")
        @Max(value = 50000, message = "A meta diária máxima é de 50.000 ml.")
        Integer targetMl
) {
}
