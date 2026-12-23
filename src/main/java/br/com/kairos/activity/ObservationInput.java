package br.com.kairos.activity;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ObservationInput(
        @Pattern(regexp = "[^\\x00]*", message = "A observação contém um caractere inválido.")
        @Size(max = 500, message = "A observação deve ter até 500 caracteres.") String observation) {
    public ObservationInput {
        observation = observation == null || observation.isBlank() ? null : observation.strip();
    }
}
