package br.com.kairos.habit;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Rotina diária, histórico e registro de realização. Ocorrências pendentes e não realizadas não são gravadas:
 * derivam da recorrência e da data, o que impede duplicidade e preserva dias não programados.
 */
@Service
class RoutineService {
    private static final int PAST_WINDOW_DAYS = 730;
    private static final int FUTURE_WINDOW_DAYS = 366;
    private static final int HISTORY_DEFAULT_DAYS = 30;
    private static final int HISTORY_MAX_DAYS = 366;

    private final HabitRepository habits;
    private final HabitScheduleRepository schedules;
    private final HabitOccurrenceRepository occurrences;
    private final Clock clock;

    RoutineService(HabitRepository habits, HabitScheduleRepository schedules,
                   HabitOccurrenceRepository occurrences, Clock clock) {
        this.habits = habits;
        this.schedules = schedules;
        this.occurrences = occurrences;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    RoutineView routine(long ownerId, LocalDate requested) {
        LocalDate today = LocalDate.now(clock);
        LocalDate date = requested == null ? today : requested;
        if (date.isBefore(today.minusDays(PAST_WINDOW_DAYS)) || date.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        List<Habit> candidates = habits.findAllByOwnerIdAndStartDateLessThanEqualOrderByIdAsc(ownerId, date);
        if (candidates.isEmpty()) {
            return new RoutineView(date, today, List.of());
        }
        List<Long> ids = candidates.stream().map(Habit::id).toList();
        Map<Long, List<HabitSchedule>> timelines = schedules.findAllByHabitIdIn(ids).stream()
                .collect(Collectors.groupingBy(HabitSchedule::habitId));
        Set<Long> done = occurrences.findAllByHabitIdInAndOccurrenceDate(ids, date).stream()
                .map(HabitOccurrence::habitId).collect(Collectors.toSet());
        List<RoutineItem> items = new ArrayList<>();
        for (Habit habit : candidates) {
            boolean scheduled = ScheduleRule.isScheduled(date, habit.startDate(), timelines.get(habit.id()));
            boolean completed = done.contains(habit.id());
            if (scheduled || completed) {
                items.add(item(habit, date, today, scheduled, completed));
            }
        }
        items.sort(Comparator.comparing(RoutineItem::scheduledTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(RoutineItem::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(RoutineItem::habitId));
        return new RoutineView(date, today, items);
    }

    @Transactional(readOnly = true)
    List<HistoryEntry> history(long ownerId, long habitId, LocalDate requestedFrom, LocalDate requestedTo) {
        Habit habit = ownedHabit(ownerId, habitId);
        LocalDate today = LocalDate.now(clock);
        LocalDate to = requestedTo == null ? today : requestedTo;
        LocalDate from = requestedFrom == null ? to.minusDays(HISTORY_DEFAULT_DAYS - 1) : requestedFrom;
        if (to.isAfter(today) || from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= HISTORY_MAX_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe um período até hoje, com no máximo 366 dias.");
        }
        if (from.isBefore(habit.startDate())) {
            from = habit.startDate();
        }
        List<HistoryEntry> entries = new ArrayList<>();
        if (from.isAfter(to)) {
            return entries;
        }
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        Set<LocalDate> done = occurrences.findAllByHabitIdAndOccurrenceDateBetween(habitId, from, to).stream()
                .map(HabitOccurrence::occurrenceDate).collect(Collectors.toSet());
        for (LocalDate day = to; !day.isBefore(from); day = day.minusDays(1)) {
            boolean scheduled = ScheduleRule.isScheduled(day, habit.startDate(), timeline);
            boolean completed = done.contains(day);
            if (scheduled || completed) {
                entries.add(new HistoryEntry(day, state(day, today, completed), scheduled));
            }
        }
        return entries;
    }

    @Transactional
    RoutineItem setCompletion(long ownerId, long habitId, LocalDate date, boolean completed) {
        Habit habit = ownedHabit(ownerId, habitId);
        LocalDate today = LocalDate.now(clock);
        if (date.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível registrar uma data futura.");
        }
        if (date.isBefore(habit.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data é anterior ao início do hábito.");
        }
        boolean recorded = occurrences.existsByHabitIdAndOccurrenceDate(habitId, date);
        boolean scheduled = ScheduleRule.isScheduled(date, habit.startDate(), schedules.findAllByHabitId(habitId));
        if (completed && !recorded) {
            if (!scheduled) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "O hábito não está programado nesta data.");
            }
            occurrences.save(new HabitOccurrence(habitId, date, clock.instant()));
            recorded = true;
        } else if (!completed && recorded) {
            occurrences.deleteByHabitIdAndOccurrenceDate(habitId, date);
            recorded = false;
        }
        return item(habit, date, today, scheduled, recorded);
    }

    private static RoutineItem item(Habit habit, LocalDate date, LocalDate today, boolean scheduled,
                                    boolean completed) {
        return new RoutineItem(habit.id(), habit.name(), habit.description(), habit.category(),
                habit.scheduledTime(), habit.durationMinutes(), state(date, today, completed), scheduled);
    }

    private static OccurrenceState state(LocalDate date, LocalDate today, boolean completed) {
        if (completed) {
            return OccurrenceState.DONE;
        }
        return date.isBefore(today) ? OccurrenceState.MISSED : OccurrenceState.PENDING;
    }

    private Habit ownedHabit(long ownerId, long id) {
        return habits.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado."));
    }
}