package br.com.kairos.hydration;

import java.time.Instant;
import java.time.LocalDate;

record HydrationEntryView(
        long id,
        LocalDate date,
        int amountMl,
        Instant recordedAt
) {
}
