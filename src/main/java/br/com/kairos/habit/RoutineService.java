package br.com.kairos.habit;

import br.com.kairos.activity.ActivityHistory;
import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.StateChange;
import br.com.kairos.progress.Streaks;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static br.com.kairos.activity.ActivityHistory.Subject.OCCURRENCE;
import static br.com.kairos.activity.ActivityState.*;

/** Combina a recorrência com o estado explícito de cada ocorrência. */
@Service
public class RoutineService {
    private static final int PAST_WINDOW_DAYS = 730;
    private static final int FUTURE_WINDOW_DAYS = 366;
    private static final int CALENDAR_MAX_DAYS = 42;
    private static final int HISTORY_DEFAULT_DAYS = 30;
    private static final int HISTORY_MAX_DAYS = 366;

    private final HabitRepository habits;
    private final HabitScheduleRepository schedules;
    private final HabitOccurrenceRepository occurrences;
    private final Clock clock;
    private final ActivityHistory changes;

    RoutineService(HabitRepository habits, HabitScheduleRepository schedules,
                   HabitOccurrenceRepository occurrences, Clock clock, ActivityHistory changes) {
        this.habits = habits;
        this.schedules = schedules;
        this.occurrences = occurrences;
        this.clock = clock;
        this.changes = changes;
    }

    @Transactional(readOnly = true)
    RoutineView routine(long ownerId, LocalDate requested) {
        LocalDate today = LocalDate.now(clock);
        LocalDate date = requested == null ? today : requested;
        if (date.isBefore(today.minusDays(PAST_WINDOW_DAYS)) || date.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        return new RoutineView(date, today, loadRange(ownerId, date, date, today).getOrDefault(date, List.of()));
    }

    @Transactional(readOnly = true)
    List<RoutineView> upcoming(long ownerId) {
        LocalDate today = LocalDate.now(clock);
        return loadRange(ownerId, today.plusDays(1), today.plusDays(7), today).entrySet().stream()
                .filter(day -> !day.getValue().isEmpty())
                .map(day -> new RoutineView(day.getKey(), today, day.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    List<RoutineView> range(long ownerId, LocalDate from, LocalDate to) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= CALENDAR_MAX_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um período de até 42 dias.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = today.minusDays(PAST_WINDOW_DAYS);
        LocalDate latest = today.plusDays(FUTURE_WINDOW_DAYS);
        LocalDate start = from.isBefore(earliest) ? earliest : from;
        LocalDate end = to.isAfter(latest) ? latest : to;
        if (start.isAfter(end)) {
            return List.of();
        }
        var days = loadRange(ownerId, start, end, today);
        return start.datesUntil(end.plusDays(1))
                .map(date -> new RoutineView(date, today, days.getOrDefault(date, List.of())))
                .toList();
    }

    public record HabitDay(int scheduled, int completed, int completedAsScheduled) {
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, HabitDay> progress(long ownerId, LocalDate from, LocalDate to) {
        var now = java.time.ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        Map<LocalDate, HabitDay> result = new LinkedHashMap<>();
        loadRange(ownerId, from, to, today).forEach((date, items) -> {
            int scheduled = 0;
            int completed = 0;
            int completedAsScheduled = 0;
            for (RoutineItem item : items) {
                boolean done = item.state() == DONE;
                if (done) {
                    completed++;
                }
                boolean upcoming = date.equals(today) && item.scheduledTime() != null
                        && item.scheduledTime().isAfter(time) && item.state() == PENDING;
                if (item.scheduled() && !upcoming && item.state() != CANCELLED) {
                    scheduled++;
                    if (done) {
                        completedAsScheduled++;
                    }
                }
            }
            result.put(date, new HabitDay(scheduled, completed, completedAsScheduled));
        });
        return result;
    }

    private Map<LocalDate, List<RoutineItem>> loadRange(long ownerId, LocalDate from, LocalDate to, LocalDate today) {
        List<Habit> candidates = habits.findAllByOwnerIdAndStartDateLessThanEqualOrderByIdAsc(ownerId, to);
        if (candidates.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = candidates.stream().map(Habit::id).toList();
        Map<Long, List<HabitSchedule>> timelines = schedules.findAllByHabitIdIn(ids).stream()
                .collect(Collectors.groupingBy(HabitSchedule::habitId));
        Map<LocalDate, Map<Long, ActivityState>> statesByDate =
                occurrences.findAllByHabitIdInAndOccurrenceDateBetween(ids, from, to).stream()
                        .collect(Collectors.groupingBy(HabitOccurrence::occurrenceDate,
                                Collectors.toMap(HabitOccurrence::habitId, HabitOccurrence::state)));
        Map<LocalDate, List<RoutineItem>> days = new LinkedHashMap<>();
        for (LocalDate date : from.datesUntil(to.plusDays(1)).toList()) {
            days.put(date, itemsForDay(date, candidates, timelines, statesByDate.getOrDefault(date, Map.of())));
        }
        return days;
    }

    private static List<RoutineItem> itemsForDay(LocalDate date, List<Habit> candidates,
                                                Map<Long, List<HabitSchedule>> timelines,
                                                Map<Long, ActivityState> states) {
        List<RoutineItem> items = new ArrayList<>();
        for (Habit habit : candidates) {
            boolean scheduled = ScheduleRule.isScheduled(date, habit.startDate(), timelines.getOrDefault(habit.id(), List.of()));
            if (scheduled || states.containsKey(habit.id())) {
                items.add(item(habit, scheduled, states.getOrDefault(habit.id(), PENDING)));
            }
        }
        items.sort(Comparator.comparing(RoutineItem::scheduledTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(RoutineItem::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(RoutineItem::habitId));
        return items;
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
        var states = statesBetween(habitId, from, to);
        for (LocalDate day = to; !day.isBefore(from); day = day.minusDays(1)) {
            boolean scheduled = ScheduleRule.isScheduled(day, habit.startDate(), timeline);
            if (scheduled || states.containsKey(day)) {
                entries.add(new HistoryEntry(day, states.getOrDefault(day, PENDING), scheduled));
            }
        }
        return entries;
    }

    @Transactional(readOnly = true)
    public Streaks.Summary streaks(long ownerId, long habitId) {
        Habit habit = ownedHabit(ownerId, habitId);
        LocalDate today = LocalDate.now(clock);
        Streaks streaks = new Streaks();
        if (habit.startDate().isAfter(today)) {
            return streaks.summary();
        }
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        var states = statesBetween(habitId, habit.startDate(), today);
        for (LocalDate date = habit.startDate(); !date.isAfter(today); date = date.plusDays(1)) {
            ActivityState state = states.getOrDefault(date, PENDING);
            if (state != CANCELLED && ScheduleRule.isScheduled(date, habit.startDate(), timeline)) {
                streaks.record(state == DONE, state == MISSED || date.isBefore(today));
            }
        }
        return streaks.summary();
    }

    private Map<LocalDate, ActivityState> statesBetween(long habitId, LocalDate from, LocalDate to) {
        return occurrences.findAllByHabitIdAndOccurrenceDateBetween(habitId, from, to).stream()
                .collect(Collectors.toMap(HabitOccurrence::occurrenceDate, HabitOccurrence::state));
    }

    @Transactional(readOnly = true)
    public boolean canReflect(long ownerId, long habitId, LocalDate date) {
        Habit habit = ownedHabit(ownerId, habitId);
        return date.isBefore(LocalDate.now(clock))
                && ScheduleRule.isScheduled(date, habit.startDate(), schedules.findAllByHabitId(habitId))
                && occurrences.findByHabitIdAndOccurrenceDate(habitId, date)
                        .map(occurrence -> occurrence.state() == PENDING || occurrence.state() == MISSED)
                        .orElse(true);
    }

    @Transactional
    RoutineItem setCompletion(long ownerId, long habitId, LocalDate date, boolean completed) {
        return changeState(ownerId, habitId, date, new StateChange(completed ? DONE : PENDING, null, null, null));
    }

    @Transactional
    RoutineItem changeState(long ownerId, long habitId, LocalDate date, StateChange change) {
        Habit habit = habits.findLockedByIdAndOwnerId(habitId, ownerId).orElseThrow(RoutineService::missingHabit);
        LocalDate today = LocalDate.now(clock);
        if (date.isAfter(today) && (change.state() == DONE || change.state() == MISSED)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível registrar uma data futura.");
        }
        if (date.isBefore(habit.startDate()) || date.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        var found = occurrences.findByHabitIdAndOccurrenceDate(habitId, date);
        boolean scheduled = ScheduleRule.isScheduled(date, habit.startDate(), schedules.findAllByHabitId(habitId));
        if (!scheduled && found.isEmpty() && change.state() != PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O hábito não está programado nesta data.");
        }
        ActivityState previous = found.map(HabitOccurrence::state).orElse(PENDING);
        change.validateFrom(previous);
        if (found.isPresent() || change.state() != PENDING) {
            var occurrence = found.orElseGet(() -> occurrences.save(new HabitOccurrence(habitId, date)));
            changes.record(OCCURRENCE, occurrence.id(), previous, change);
            occurrence.changeState(change.state(), clock.instant());
        }
        return item(habit, scheduled, change.state());
    }

    @Transactional(readOnly = true)
    List<ActivityHistory.Entry> occurrenceHistory(long ownerId, long habitId, LocalDate date) {
        ownedHabit(ownerId, habitId);
        return occurrences.findByHabitIdAndOccurrenceDate(habitId, date)
                .map(occurrence -> changes.list(OCCURRENCE, occurrence.id()))
                .orElseGet(List::of);
    }

    private static RoutineItem item(Habit habit, boolean scheduled, ActivityState state) {
        return new RoutineItem(habit.id(), habit.name(), habit.description(), habit.category(),
                habit.scheduledTime(), habit.durationMinutes(), state, scheduled, habit.status());
    }

    private Habit ownedHabit(long ownerId, long id) {
        return habits.findByIdAndOwnerId(id, ownerId).orElseThrow(RoutineService::missingHabit);
    }

    private static ResponseStatusException missingHabit() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado.");
    }
}
