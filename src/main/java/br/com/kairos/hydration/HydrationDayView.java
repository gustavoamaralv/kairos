package br.com.kairos.hydration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record HydrationDayView(
        LocalDate date,
        LocalDate today,
        int consumedMl,
        Integer targetMl,
        BigDecimal percentage,
        Integer configuredTargetMl,
        Integer scheduledTargetMl,
        LocalDate scheduledEffectiveFrom,
        List<HydrationEntryView> entries
) {
}
