package br.com.kairos.hydration;

import java.math.BigDecimal;
import java.time.LocalDate;

public record HydrationHistoryDay(
        LocalDate date,
        int consumedMl,
        Integer targetMl,
        BigDecimal percentage,
        int entryCount
) {
}
