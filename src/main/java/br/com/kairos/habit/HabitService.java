package br.com.kairos.habit;

import br.com.kairos.activity.ScheduleHistory;
import br.com.kairos.activity.ScheduleHistory.Programming;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Cadastro e ciclo de vida dos hábitos. Mudanças de recorrência, pausas e arquivamentos preservam as ocorrências
 * programadas ou registradas até o dia atual (entrando em vigor no dia seguinte para hábitos já iniciados) e nunca
 * reescrevem o passado.
 */
@Service
public class HabitService {
    private static final int START_DATE_WINDOW_DAYS = 730;

    private final HabitRepository habits;
    private final HabitScheduleRepository schedules;
    private final HabitOccurrenceRepository occurrences;
    private final Clock clock;
    private final ScheduleHistory scheduling;

    HabitService(HabitRepository habits, HabitScheduleRepository schedules, HabitOccurrenceRepository occurrences,
                 Clock clock, ScheduleHistory scheduling) {
        this.habits = habits;
        this.schedules = schedules;
        this.occurrences = occurrences;
        this.clock = clock;
        this.scheduling = scheduling;
    }

    @Transactional(readOnly = true)
    public List<HabitView> list(long ownerId) {
        List<Habit> owned = habits.findAllByOwnerIdOrderByIdAsc(ownerId);
        if (owned.isEmpty()) {
            return List.of();
        }
        Map<Long, List<HabitSchedule>> timelines = schedules
                .findAllByHabitIdIn(owned.stream().map(Habit::id).toList()).stream()
                .collect(Collectors.groupingBy(HabitSchedule::habitId));
        return owned.stream()
                .map(habit -> habit.view(ScheduleRule.latest(timelines.get(habit.id()))))
                .toList();
    }

    @Transactional(readOnly = true)
    public HabitView find(long ownerId, long id) {
        Habit habit = ownedHabit(ownerId, id);
        return viewOf(habit, schedules.findAllByHabitId(id));
    }

    @Transactional
    public HabitView create(long ownerId, HabitInput input) {
        validateStartDate(input.startDate());
        Habit habit = habits.save(new Habit(ownerId, input));
        HabitSchedule first = schedules.save(
                new HabitSchedule(habit.id(), input.startDate(), input.weekdaysMask(), true)
                        .timing(input.scheduledTime(), input.durationMinutes()));
        return viewOf(habit, List.of(first));
    }

    @Transactional
    HabitView update(long ownerId, long id, HabitInput input) {
        Habit habit = lockedHabit(ownerId, id);
        requireNotArchived(habit);
        LocalDate today = LocalDate.now(clock);
        LocalDate previousStart = habit.startDate();
        List<HabitSchedule> timeline = schedules.findAllByHabitId(id);
        HabitSchedule original = ScheduleRule.latest(timeline);
        Programming previous = programming(previousStart, original);
        requireExpected(input.expectedSchedule(), previous);
        boolean startChanged = !input.startDate().equals(previousStart);
        if (startChanged) {
            validateStartDate(input.startDate());
            if (input.startDate().isAfter(previousStart)
                    && hasOccurrenceBefore(id, previousStart, timeline, input.startDate(), today)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Há ocorrências anteriores à nova data de início. Escolha uma data até a primeira ocorrência.");
            }
            habit.startDate(input.startDate());
        }
        habit.update(input);
        int mask = input.weekdaysMask();
        boolean active = habit.status() == HabitStatus.ACTIVE;
        if (startChanged && (previousStart.isAfter(today) || habit.startDate().isAfter(today))) {
            schedules.deleteAll(timeline);
            schedules.flush();
            HabitSchedule reset = schedules.save(new HabitSchedule(habit.id(), habit.startDate(), mask, active)
                    .timing(input.scheduledTime(), input.durationMinutes()));
            verifyNoCollisions(habit, List.of(reset));
            recordSeries(habit, ScheduleHistory.Scope.SERIES_SETTINGS, previous, programming(habit.startDate(), reset), input.observation());
            return viewOf(habit, List.of(reset));
        }
        HabitSchedule latest = ScheduleRule.latest(timeline);
        if (!matches(latest, mask, latest.active(), input.scheduledTime(), input.durationMinutes())) {
            LocalDate effective = afterTodayOrStart(habit, today);
            timeline = changeConfiguration(habit, timeline, effective, mask,
                    input.scheduledTime(), input.durationMinutes());
        }
        verifyNoCollisions(habit, timeline);
        recordSeries(habit, ScheduleHistory.Scope.SERIES_SETTINGS, previous,
                programming(habit.startDate(), ScheduleRule.latest(timeline)), input.observation());
        return viewOf(habit, timeline);
    }

    @Transactional
    HabitView pause(long ownerId, long id) {
        Habit habit = lockedHabit(ownerId, id);
        if (habit.status() != HabitStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Somente hábitos ativos podem ser pausados.");
        }
        return transition(habit, HabitStatus.PAUSED);
    }

    @Transactional
    HabitView resume(long ownerId, long id) {
        Habit habit = lockedHabit(ownerId, id);
        if (habit.status() != HabitStatus.PAUSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Somente hábitos pausados podem ser retomados.");
        }
        return transition(habit, HabitStatus.ACTIVE);
    }

    @Transactional
    public HabitView archive(long ownerId, long id) {
        Habit habit = lockedHabit(ownerId, id);
        requireNotArchived(habit);
        return transition(habit, HabitStatus.ARCHIVED);
    }

    private HabitView transition(Habit habit, HabitStatus status) {
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habit.id());
        habit.status(status);
        LocalDate today = LocalDate.now(clock);
        boolean active = status == HabitStatus.ACTIVE;
        LocalDate effectiveFrom = active ? resumeFrom(habit, timeline, today) : afterTodayOrStart(habit, today);
        timeline = ensureBoundary(habit, timeline, effectiveFrom);
        for (HabitSchedule entry : timeline) {
            if (!entry.effectiveFrom().isBefore(effectiveFrom)) {
                entry.change(entry.weekdaysMask(), active);
            }
        }
        verifyNoCollisions(habit, timeline);
        return viewOf(habit, timeline);
    }

    private static LocalDate afterTodayOrStart(Habit habit, LocalDate today) {
        return habit.startDate().isAfter(today) ? habit.startDate() : today.plusDays(1);
    }

    private static LocalDate resumeFrom(Habit habit, List<HabitSchedule> timeline, LocalDate today) {
        if (habit.startDate().isAfter(today)) {
            return habit.startDate();
        }
        HabitSchedule current = ScheduleRule.applicable(today, timeline);
        return current != null && current.active() ? today.plusDays(1) : today;
    }

    @Transactional(readOnly = true)
    HabitView configuration(long ownerId, long id, LocalDate date) {
        Habit habit = ownedHabit(ownerId, id);
        return habit.view(ScheduleRule.applicable(date, schedules.findAllByHabitId(id)));
    }

    @Transactional
    void editSchedule(long ownerId, long id, LocalDate origin, HabitScheduleEdit edit) {
        Habit habit = lockedHabit(ownerId, id);
        requireNotArchived(habit);
        LocalDate today = LocalDate.now(clock);
        validateRoutineDate(edit.selectedDate(), today);
        List<HabitSchedule> timeline = schedules.findAllByHabitId(id);
        HabitOccurrence occurrence = occurrences.findByHabitIdAndOccurrenceDate(id, origin).orElse(null);
        if (occurrence != null && occurrence.deleted()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada.");
        }
        LocalDate current = occurrence == null ? origin : occurrence.effectiveDate();
        if (!current.equals(edit.selectedDate()) || (occurrence == null
                && !ScheduleRule.isScheduled(origin, habit.startDate(), timeline))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A ocorrência mudou. Atualize a agenda e tente novamente.");
        }

        if (edit.scope() == HabitScheduleEdit.Scope.ONLY_THIS) {
            LocalDate target = edit.effectiveDate();
            validateRoutineDate(target, today);
            boolean occupied = occurrences.findByHabitIdAndEffectiveDate(id, target)
                    .filter(other -> !other.deleted() && !other.occurrenceDate().equals(origin)).isPresent();
            boolean otherOrigin = !target.equals(origin)
                    && (occurrences.findByHabitIdAndOccurrenceDate(id, target).filter(other -> !other.deleted()).isPresent()
                        || (occurrences.findByHabitIdAndOccurrenceDate(id, target).isEmpty()
                            && ScheduleRule.isScheduled(target, habit.startDate(), timeline)));
            if (occupied || (!target.equals(current) && otherOrigin)) {
                throw collision(target);
            }
            HabitSchedule schedule = ScheduleRule.applicable(current, timeline);
            boolean overridden = occurrence != null && occurrence.scheduleException();
            LocalTime currentTime = overridden ? occurrence.scheduledTime() : schedule.scheduledTime();
            Integer currentDuration = overridden ? occurrence.durationMinutes() : schedule.durationMinutes();
            Programming previous = new Programming(current, currentTime, currentDuration, null);
            requireExpected(edit.expectedSchedule(), previous);
            Programming next = new Programming(target, edit.scheduledTime(), edit.durationMinutes(), null);
            if (previous.equals(next)) {
                return;
            }
            if (occurrence == null) {
                occurrence = new HabitOccurrence(id, origin);
            }
            occurrence.reschedule(target, edit.scheduledTime(), edit.durationMinutes());
            occurrences.save(occurrence);
            scheduling.record(ScheduleHistory.Subject.OCCURRENCE, occurrence.id(), ScheduleHistory.Scope.INDIVIDUAL,
                    previous, next, edit.observation());
            return;
        }

        LocalDate effective = edit.scope() == HabitScheduleEdit.Scope.ALL || current.isBefore(today) ? today : current;
        if (effective.isBefore(habit.startDate())) {
            effective = habit.startDate();
        }
        HabitSchedule applicable = ScheduleRule.applicable(effective, timeline);
        requireExpected(edit.expectedSchedule(), programming(effective, applicable));
        if (edit.name() != null) {
            habit.updateMetadata(edit.name(), edit.description(), edit.category());
        }
        Programming next = new Programming(effective, edit.scheduledTime(), edit.durationMinutes(), edit.weekdaysMask());
        Programming previous = programming(effective, applicable);
        if (next.equals(previous)) {
            LocalDate boundary = effective;
            previous = timeline.stream().filter(entry -> entry.effectiveFrom().isAfter(boundary))
                    .sorted(Comparator.comparing(HabitSchedule::effectiveFrom))
                    .map(entry -> programming(boundary, entry))
                    .filter(entry -> !entry.equals(next)).findFirst().orElse(previous);
        }
        if (next.equals(previous)) return;
        timeline = changeConfiguration(habit, timeline, effective, edit.weekdaysMask(),
                edit.scheduledTime(), edit.durationMinutes());
        verifyNoCollisions(habit, timeline);
        recordSeries(habit, ScheduleHistory.Scope.valueOf(edit.scope().name()), previous, next, edit.observation());
    }

    enum DeleteScope { ONLY_THIS, THIS_AND_FOLLOWING }

    @Transactional
    void deleteOccurrences(long ownerId, long id, LocalDate origin, DeleteScope scope, LocalDate selectedDate) {
        Habit habit = lockedHabit(ownerId, id);
        LocalDate today = LocalDate.now(clock);
        validateRoutineDate(selectedDate, today);
        List<HabitSchedule> timeline = schedules.findAllByHabitId(id);
        HabitOccurrence occurrence = occurrences.findByHabitIdAndOccurrenceDate(id, origin).orElse(null);
        if (occurrence != null && occurrence.deleted()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ocorrência não encontrada.");
        }
        LocalDate current = occurrence == null ? origin : occurrence.effectiveDate();
        if (!current.equals(selectedDate) || (occurrence == null
                && !ScheduleRule.isScheduled(origin, habit.startDate(), timeline))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A ocorrência mudou. Atualize a rotina e tente novamente.");
        }

        if (scope == DeleteScope.ONLY_THIS) {
            if (occurrence == null) {
                occurrence = new HabitOccurrence(id, origin);
            }
            boolean restoreOrigin = !occurrence.effectiveDate().equals(origin)
                    && occurrences.findByHabitIdAndEffectiveDate(id, origin).isEmpty();
            occurrence.markDeleted(restoreOrigin);
            occurrences.save(occurrence);
            return;
        }

        for (HabitOccurrence existing : occurrences.findAllByHabitId(id)) {
            if (!existing.deleted() && (existing.occurrenceDate().equals(origin)
                    || !existing.effectiveDate().isBefore(current))) {
                existing.markDeleted(false);
            }
        }
        LocalDate effectiveFrom = current.isBefore(habit.startDate()) ? habit.startDate() : current;
        timeline = ensureBoundary(habit, timeline, effectiveFrom);
        for (HabitSchedule entry : timeline) {
            if (!entry.effectiveFrom().isBefore(effectiveFrom)) {
                entry.change(entry.weekdaysMask(), false);
            }
        }
        if (!effectiveFrom.isAfter(today) || timeline.stream().noneMatch(HabitSchedule::active)) {
            habit.status(HabitStatus.ARCHIVED);
        }
    }

    private static void requireExpected(Programming expected, Programming current) {
        if (expected != null && !expected.equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A programação mudou. Atualize a agenda e tente novamente.");
        }
    }

    private static Programming programming(LocalDate date, HabitSchedule schedule) {
        return new Programming(date, schedule.scheduledTime(), schedule.durationMinutes(), schedule.weekdaysMask());
    }

    private void recordSeries(Habit habit, ScheduleHistory.Scope scope, Programming previous, Programming next,
                              String observation) {
        scheduling.record(ScheduleHistory.Subject.HABIT, habit.id(), scope, previous, next, observation);
    }

    @Transactional(readOnly = true)
    List<ScheduleHistory.Entry> schedulingHistory(long ownerId, long id, LocalDate origin) {
        ownedHabit(ownerId, id);
        if (origin == null) return scheduling.list(ScheduleHistory.Subject.HABIT, id);
        return occurrences.findByHabitIdAndOccurrenceDate(id, origin)
                .map(occurrence -> scheduling.list(ScheduleHistory.Subject.OCCURRENCE, occurrence.id()))
                .orElseGet(List::of);
    }

    private static void validateRoutineDate(LocalDate date, LocalDate today) {
        if (date.isBefore(today.minusDays(730)) || date.isAfter(today.plusDays(366))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período da agenda.");
        }
    }

    private void verifyNoCollisions(Habit habit, List<HabitSchedule> timeline) {
        for (HabitOccurrence exception : occurrences.findAllByHabitIdAndScheduleExceptionTrue(habit.id())) {
            if (exception.deleted()) continue;
            LocalDate date = exception.effectiveDate();
            if (!date.equals(exception.occurrenceDate()) && ScheduleRule.isScheduled(date, habit.startDate(), timeline)) {
                throw collision(date);
            }
        }
    }

    private static ResponseStatusException collision(LocalDate date) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Já existe uma ocorrência deste hábito em " + date + ".");
    }

    private List<HabitSchedule> changeConfiguration(Habit habit, List<HabitSchedule> timeline, LocalDate from,
                                                    int mask, LocalTime time, Integer duration) {
        List<HabitSchedule> updated = ensureBoundary(habit, timeline, from);
        for (HabitSchedule entry : updated) {
            if (!entry.effectiveFrom().isBefore(from)) {
                entry.change(mask, entry.active());
                entry.timing(time, duration);
            }
        }
        List<HabitSchedule> kept = new ArrayList<>();
        for (HabitSchedule entry : updated) {
            if (!entry.effectiveFrom().isBefore(from) && !kept.isEmpty()
                    && matches(kept.getLast(), entry.weekdaysMask(), entry.active(),
                            entry.scheduledTime(), entry.durationMinutes())) {
                schedules.delete(entry);
            } else {
                kept.add(entry);
            }
        }
        return kept;
    }

    private List<HabitSchedule> ensureBoundary(Habit habit, List<HabitSchedule> timeline, LocalDate from) {
        HabitSchedule current = ScheduleRule.applicable(from, timeline);
        if (current.effectiveFrom().equals(from)) {
            return timeline.stream().sorted(Comparator.comparing(HabitSchedule::effectiveFrom)).toList();
        }
        HabitSchedule boundary = schedules.save(new HabitSchedule(habit.id(), from, current.weekdaysMask(), current.active())
                .timing(current.scheduledTime(), current.durationMinutes()));
        return Stream.concat(timeline.stream(), Stream.of(boundary))
                .sorted(Comparator.comparing(HabitSchedule::effectiveFrom)).toList();
    }

    private static boolean matches(HabitSchedule entry, int mask, boolean active, LocalTime time, Integer duration) {
        return entry.weekdaysMask() == mask && entry.active() == active
                && Objects.equals(entry.scheduledTime(), time) && Objects.equals(entry.durationMinutes(), duration);
    }

    private boolean hasOccurrenceBefore(long habitId, LocalDate previousStart, List<HabitSchedule> timeline,
                                        LocalDate newStart, LocalDate today) {
        if (occurrences.existsByHabitIdAndOccurrenceDateBefore(habitId, newStart)) {
            return true;
        }
        LocalDate lastToCheck = newStart.minusDays(1);
        if (lastToCheck.isAfter(today)) {
            lastToCheck = today;
        }
        for (LocalDate day = previousStart; !day.isAfter(lastToCheck); day = day.plusDays(1)) {
            if (ScheduleRule.isScheduled(day, previousStart, timeline)) {
                return true;
            }
        }
        return false;
    }

    private HabitView viewOf(Habit habit, Collection<HabitSchedule> timeline) {
        return habit.view(ScheduleRule.latest(List.copyOf(timeline)));
    }

    private void validateStartDate(LocalDate startDate) {
        LocalDate today = LocalDate.now(clock);
        if (startDate.isBefore(today.minusDays(START_DATE_WINDOW_DAYS))
                || startDate.isAfter(today.plusDays(START_DATE_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data de início deve estar entre dois anos atrás e dois anos à frente.");
        }
    }

    private static void requireNotArchived(Habit habit) {
        if (habit.status() == HabitStatus.ARCHIVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hábito arquivado não pode ser alterado.");
        }
    }

    private Habit lockedHabit(long ownerId, long id) {
        return habits.findLockedByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado."));
    }

    private Habit ownedHabit(long ownerId, long id) {
        return habits.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado."));
    }
}
