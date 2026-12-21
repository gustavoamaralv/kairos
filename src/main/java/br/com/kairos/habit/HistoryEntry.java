package br.com.kairos.habit;

import java.time.LocalDate;

record HistoryEntry(LocalDate date, OccurrenceState state, boolean scheduled) {
}