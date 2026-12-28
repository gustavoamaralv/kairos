package br.com.kairos.journal;

import java.time.Instant;
import java.time.LocalDate;

public record WeeklyReviewView(LocalDate weekStart, LocalDate weekEnd, String wins, String obstacles,
                               String goalAdjustments, Instant updatedAt) {
}
