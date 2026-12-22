package br.com.kairos.habit;

import br.com.kairos.activity.ActivityState;
import java.time.LocalDate;

record HistoryEntry(LocalDate date, ActivityState state, boolean scheduled) {
}
