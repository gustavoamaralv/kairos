package br.com.kairos.habit;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Regra pura que decide se um hábito está programado em uma data, a partir da linha do tempo de recorrência.
 * Não consulta banco nem relógio, o que a mantém testável.
 */
final class ScheduleRule {
    private ScheduleRule() {
    }

    static boolean isScheduled(LocalDate date, LocalDate startDate, List<HabitSchedule> timeline) {
        if (date.isBefore(startDate)) {
            return false;
        }
        HabitSchedule applicable = applicable(date, timeline);
        return applicable != null && applicable.active()
                && Weekdays.includes(applicable.weekdaysMask(), date.getDayOfWeek());
    }

    /** Trecho mais recente com início até a data. Antes do primeiro trecho vale o primeiro. */
    static HabitSchedule applicable(LocalDate date, List<HabitSchedule> timeline) {
        HabitSchedule earliest = null;
        HabitSchedule match = null;
        for (HabitSchedule entry : timeline) {
            if (earliest == null || entry.effectiveFrom().isBefore(earliest.effectiveFrom())) {
                earliest = entry;
            }
            if (!entry.effectiveFrom().isAfter(date)
                    && (match == null || entry.effectiveFrom().isAfter(match.effectiveFrom()))) {
                match = entry;
            }
        }
        return match != null ? match : earliest;
    }

    static HabitSchedule latest(List<HabitSchedule> timeline) {
        return timeline.stream().max(Comparator.comparing(HabitSchedule::effectiveFrom)).orElseThrow();
    }
}
