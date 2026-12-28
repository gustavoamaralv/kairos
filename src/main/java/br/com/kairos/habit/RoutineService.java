package br.com.kairos.habit;

import br.com.kairos.activity.ActivityHistory;
import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.ObservationInput;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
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
        return new RoutineView(date, today, loadRange(ownerId, date, date).getOrDefault(date, List.of()));
    }

    @Transactional(readOnly = true)
    List<RoutineView> upcoming(long ownerId) {
        LocalDate today = LocalDate.now(clock);
        return loadRange(ownerId, today.plusDays(1), today.plusDays(7)).entrySet().stream()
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
        var days = loadRange(ownerId, start, end);
        return start.datesUntil(end.plusDays(1))
                .map(date -> new RoutineView(date, today, days.getOrDefault(date, List.of())))
                .toList();
    }

    public record HabitDay(int scheduled, int completed, int completedAsScheduled) {
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, List<RoutineItem>> progressItems(long ownerId, LocalDate from, LocalDate to) {
        return loadRange(ownerId, from, to);
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, HabitDay> progress(long ownerId, LocalDate from, LocalDate to) {
        var now = java.time.ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        Map<LocalDate, HabitDay> result = new LinkedHashMap<>();
        progressItems(ownerId, from, to).forEach((date, items) -> {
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

    private Map<LocalDate, List<RoutineItem>> loadRange(long ownerId, LocalDate from, LocalDate to) {
        List<Habit> candidates = habits.findAllByOwnerIdOrderByIdAsc(ownerId);
        if (candidates.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = candidates.stream().map(Habit::id).toList();
        Map<Long, List<HabitSchedule>> timelines = schedules.findAllByHabitIdIn(ids).stream()
                .collect(Collectors.groupingBy(HabitSchedule::habitId));
        OccurrenceDays daysWithRecords = new OccurrenceDays(occurrences.findInRange(ids, from, to));
        Map<LocalDate, List<RoutineItem>> days = new LinkedHashMap<>();
        for (LocalDate date : from.datesUntil(to.plusDays(1)).toList()) {
            days.put(date, itemsForDay(date, candidates, timelines, daysWithRecords));
        }
        return days;
    }

    private record Slot(long habitId, LocalDate date) {}

    private static final class OccurrenceDays {
        private final Map<Slot, HabitOccurrence> byDate = new HashMap<>();
        private final Set<Slot> movedAway = new HashSet<>();

        OccurrenceDays(List<HabitOccurrence> records) {
            for (HabitOccurrence record : records) {
                if (record.deleted()) {
                    movedAway.add(new Slot(record.habitId(), record.occurrenceDate()));
                    continue;
                }
                byDate.put(new Slot(record.habitId(), record.effectiveDate()), record);
                if (!record.effectiveDate().equals(record.occurrenceDate())) {
                    movedAway.add(new Slot(record.habitId(), record.occurrenceDate()));
                }
            }
        }

        RoutineItem item(Habit habit, LocalDate date, List<HabitSchedule> timeline, java.time.ZoneId zone) {
            Slot slot = new Slot(habit.id(), date);
            HabitOccurrence record = byDate.get(slot);
            boolean scheduled = record != null && record.scheduleException()
                    || (!movedAway.contains(slot) && ScheduleRule.isScheduled(date, habit.startDate(), timeline));
            return scheduled || record != null
                    ? RoutineService.item(habit, date, timeline, scheduled, record, zone)
                    : null;
        }
    }

    private List<RoutineItem> itemsForDay(LocalDate date, List<Habit> candidates,
                                          Map<Long, List<HabitSchedule>> timelines, OccurrenceDays records) {
        List<RoutineItem> items = new ArrayList<>();
        for (Habit habit : candidates) {
            RoutineItem item = records.item(habit, date, timelines.getOrDefault(habit.id(), List.of()), clock.getZone());
            if (item != null) {
                items.add(item);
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
        List<HistoryEntry> entries = new ArrayList<>();
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        var records = new OccurrenceDays(occurrences.findInRange(List.of(habitId), from, to));
        for (LocalDate day = to; !day.isBefore(from); day = day.minusDays(1)) {
            RoutineItem item = records.item(habit, day, timeline, clock.getZone());
            if (item != null) {
                entries.add(new HistoryEntry(day, item.state(), item.scheduled(), item.occurrenceDate(),
                        item.scheduledTime(), item.durationMinutes()));
            }
        }
        return entries;
    }

    @Transactional(readOnly = true)
    public Streaks.Summary streaks(long ownerId, long habitId) {
        Habit habit = ownedHabit(ownerId, habitId);
        LocalDate today = LocalDate.now(clock);
        Streaks streaks = new Streaks();
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        // An individual move may precede the start date or bring a future occurrence into the past.
        LocalDate from = occurrences.findAllByHabitIdAndScheduleExceptionTrue(habitId).stream()
                .filter(occ -> !occ.deleted())
                .map(HabitOccurrence::effectiveDate)
                .filter(date -> date.isBefore(habit.startDate()))
                .min(Comparator.naturalOrder()).orElse(habit.startDate());
        if (from.isAfter(today)) {
            return streaks.summary();
        }
        var records = new OccurrenceDays(occurrences.findInRange(List.of(habitId), from, today));
        for (LocalDate date = from; !date.isAfter(today); date = date.plusDays(1)) {
            RoutineItem item = records.item(habit, date, timeline, clock.getZone());
            if (item != null && item.scheduled() && item.state() != CANCELLED) {
                streaks.record(item.state() == DONE, item.state() == MISSED || date.isBefore(today));
            }
        }
        return streaks.summary();
    }

    @Transactional(readOnly = true)
    public boolean canReflect(long ownerId, long habitId, LocalDate date) {
        Habit habit = ownedHabit(ownerId, habitId);
        HabitOccurrence record = occurrences.findByHabitIdAndOccurrenceDate(habitId, date).orElse(null);
        if (record != null && record.deleted()) {
            return false;
        }
        LocalDate effective = record == null ? date : record.effectiveDate();
        return effective.isBefore(LocalDate.now(clock))
                && (record != null && record.scheduleException()
                    || ScheduleRule.isScheduled(date, habit.startDate(), schedules.findAllByHabitId(habitId)))
                && (record == null || record.state() == PENDING || record.state() == MISSED);
    }

    @Transactional
    public RoutineItem setCompletion(long ownerId, long habitId, LocalDate date, boolean completed) {
        return setCompletion(ownerId, habitId, date, completed, null);
    }

    @Transactional
    public RoutineItem setCompletion(long ownerId, long habitId, LocalDate date, boolean completed,
                                     LocalDate confirmedScheduledDate) {
        return changeState(ownerId, habitId, date, new StateChange(completed ? DONE : PENDING, null, null, null),
                confirmedScheduledDate);
    }

    @Transactional
    RoutineItem changeState(long ownerId, long habitId, LocalDate date, StateChange change) {
        return changeState(ownerId, habitId, date, change, null);
    }

    @Transactional
    RoutineItem changeState(long ownerId, long habitId, LocalDate date, StateChange change,
                            LocalDate confirmedScheduledDate) {
        Habit habit = habits.findLockedByIdAndOwnerId(habitId, ownerId).orElseThrow(RoutineService::missingHabit);
        LocalDate today = LocalDate.now(clock);
        var found = occurrences.findByHabitIdAndOccurrenceDate(habitId, date);
        if (found.isPresent() && found.get().deleted()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada.");
        }
        if (found.isEmpty() && occurrences.findByHabitIdAndEffectiveDate(habitId, date)
                .filter(occ -> !occ.deleted()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use a data original da ocorrência reagendada.");
        }
        LocalDate effective = found.map(HabitOccurrence::effectiveDate).orElse(date);
        if (effective.isAfter(today)) {
            if (change.state() == MISSED) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Não é possível registrar uma data futura.");
            }
            if (change.state() == DONE && !effective.equals(confirmedScheduledDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Confirme a conclusão antecipada para a data programada.");
            }
        }
        if ((found.isEmpty() && date.isBefore(habit.startDate())) || effective.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        boolean scheduled = found.map(HabitOccurrence::scheduleException).orElse(false)
                || ScheduleRule.isScheduled(date, habit.startDate(), timeline);
        if (!scheduled && found.isEmpty() && change.state() != PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O hábito não está programado nesta data.");
        }
        ActivityState previous = found.map(HabitOccurrence::state).orElse(PENDING);
        change.validateFrom(previous);
        HabitOccurrence occurrence = found.orElse(null);
        if (occurrence != null || change.state() != PENDING) {
            if (occurrence == null) occurrence = occurrences.save(new HabitOccurrence(habitId, date));
            changes.record(OCCURRENCE, occurrence.id(), previous, change);
            occurrence.changeState(change.state(), clock.instant());
            if (change.state() == MISSED && (previous == MISSED || change.details() != null)) {
                occurrence.updateObservation(change.details());
            }
        }
        return item(habit, effective, timeline, scheduled, occurrence, clock.getZone());
    }

    @Transactional
    RoutineItem updateObservation(long ownerId, long habitId, LocalDate date, ObservationInput input) {
        Habit habit = habits.findLockedByIdAndOwnerId(habitId, ownerId).orElseThrow(RoutineService::missingHabit);
        LocalDate today = LocalDate.now(clock);
        var found = occurrences.findByHabitIdAndOccurrenceDate(habitId, date);
        if (found.isPresent() && found.get().deleted()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada.");
        }
        if (found.isEmpty() && occurrences.findByHabitIdAndEffectiveDate(habitId, date)
                .filter(occ -> !occ.deleted()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Use a data original da ocorrência reagendada.");
        }
        LocalDate effective = found.map(HabitOccurrence::effectiveDate).orElse(date);
        if ((found.isEmpty() && date.isBefore(habit.startDate()))
                || effective.isBefore(today.minusDays(PAST_WINDOW_DAYS))
                || effective.isAfter(today.plusDays(FUTURE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habitId);
        boolean scheduled = found.map(HabitOccurrence::scheduleException).orElse(false)
                || ScheduleRule.isScheduled(date, habit.startDate(), timeline);
        if (!scheduled && found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O hábito não está programado nesta data.");
        }
        HabitOccurrence occurrence = found.orElse(null);
        if (occurrence == null && input.observation() != null) {
            occurrence = occurrences.save(new HabitOccurrence(habitId, date));
        }
        if (occurrence != null) {
            occurrence.updateObservation(input.observation());
            if (occurrence.state() == MISSED) {
                var latest = changes.list(OCCURRENCE, occurrence.id()).stream()
                        .filter(entry -> entry.newState() == MISSED)
                        .findFirst().orElse(null);
                changes.record(OCCURRENCE, occurrence.id(), MISSED,
                        new StateChange(MISSED, MISSED, latest == null ? null : latest.reason(), input.observation()));
            }
        }
        return item(habit, effective, timeline, scheduled, occurrence, clock.getZone());
    }

    @Transactional(readOnly = true)
    List<ActivityHistory.Entry> occurrenceHistory(long ownerId, long habitId, LocalDate date) {
        ownedHabit(ownerId, habitId);
        return occurrences.findByHabitIdAndOccurrenceDate(habitId, date)
                .map(occurrence -> changes.list(OCCURRENCE, occurrence.id()))
                .orElseGet(List::of);
    }

    private static RoutineItem item(Habit habit, LocalDate date, List<HabitSchedule> timeline,
                                    boolean scheduled, HabitOccurrence record, java.time.ZoneId zone) {
        HabitSchedule schedule = ScheduleRule.applicable(date, timeline);
        boolean exception = record != null && record.scheduleException();
        LocalTime time = exception ? record.scheduledTime() : schedule.scheduledTime();
        ActivityState state = record == null ? PENDING : record.state();
        java.time.Instant completedAt = record == null ? null : record.completedAt();
        boolean early = false;
        if (state == DONE && completedAt != null) {
            var completedZdt = completedAt.atZone(zone);
            LocalDate completedDate = completedZdt.toLocalDate();
            early = completedDate.isBefore(date)
                    || (completedDate.equals(date) && time != null && completedZdt.toLocalTime().isBefore(time));
        }
        return new RoutineItem(habit.id(), habit.name(), habit.description(), habit.category(),
                record == null ? null : record.observation(),
                time,
                exception ? record.durationMinutes() : schedule.durationMinutes(),
                state, scheduled, habit.status(),
                record == null ? date : record.occurrenceDate(),
                completedAt, early);
    }

    private Habit ownedHabit(long ownerId, long id) {
        return habits.findByIdAndOwnerId(id, ownerId).orElseThrow(RoutineService::missingHabit);
    }

    private static ResponseStatusException missingHabit() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado.");
    }
}
