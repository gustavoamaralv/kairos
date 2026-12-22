package br.com.kairos.activity;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static br.com.kairos.activity.ActivityState.MISSED;
import static br.com.kairos.activity.ActivityState.PENDING;

public record StateChange(@NotNull ActivityState state, ActivityState expectedState, MissedReason reason,
                          @Pattern(regexp = "[^\\x00]*", message = "A observação contém um caractere inválido.")
                          @Size(max = 500) String details) {
    public StateChange {
        details = details == null || details.isBlank() ? null : details.strip();
    }

    public void validateFrom(ActivityState previous) {
        if (expectedState != null && previous != expectedState) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O estado mudou. Atualize e tente de novo.");
        }
        if (state != MISSED && (reason != null || details != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Motivo e observação são exclusivos de atividades não realizadas.");
        }
        if (state != previous && previous != PENDING && state != PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reabra a atividade antes de mudar seu estado.");
        }
    }
}
