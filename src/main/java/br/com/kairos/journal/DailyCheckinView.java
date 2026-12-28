package br.com.kairos.journal;

import java.time.Instant;
import java.time.LocalDate;

public record DailyCheckinView(LocalDate date, Integer mood, Integer energy, String note,
                               String highlights, String adjustments, Instant updatedAt) {
}
