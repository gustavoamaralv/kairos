package br.com.kairos.habit;

import java.time.LocalDate;
import java.util.List;

record RoutineView(LocalDate date, LocalDate today, List<RoutineItem> items) {
}