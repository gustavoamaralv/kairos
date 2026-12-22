package br.com.kairos.habit;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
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
class HabitService {
    private static final int START_DATE_WINDOW_DAYS = 730;

    private final HabitRepository habits;
    private final HabitScheduleRepository schedules;
    private final HabitOccurrenceRepository occurrences;
    private final Clock clock;

    HabitService(HabitRepository habits, HabitScheduleRepository schedules, HabitOccurrenceRepository occurrences,
                 Clock clock) {
        this.habits = habits;
        this.schedules = schedules;
        this.occurrences = occurrences;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<HabitView> list(long ownerId) {
        List<Habit> owned = habits.findAllByOwnerIdOrderByIdAsc(ownerId);
        if (owned.isEmpty()) {
            return List.of();
        }
        Map<Long, List<HabitSchedule>> timelines = schedules
                .findAllByHabitIdIn(owned.stream().map(Habit::id).toList()).stream()
                .collect(Collectors.groupingBy(HabitSchedule::habitId));
        return owned.stream()
                .map(habit -> habit.view(ScheduleRule.latest(timelines.get(habit.id())).weekdaysMask()))
                .toList();
    }

    @Transactional(readOnly = true)
    HabitView find(long ownerId, long id) {
        Habit habit = ownedHabit(ownerId, id);
        return viewOf(habit, schedules.findAllByHabitId(id));
    }

    @Transactional
    HabitView create(long ownerId, HabitInput input) {
        validateStartDate(input.startDate());
        Habit habit = habits.save(new Habit(ownerId, input));
        HabitSchedule first = schedules.save(
                new HabitSchedule(habit.id(), input.startDate(), input.weekdaysMask(), true));
        return viewOf(habit, List.of(first));
    }

    @Transactional
    HabitView update(long ownerId, long id, HabitInput input) {
        Habit habit = lockedHabit(ownerId, id);
        requireNotArchived(habit);
        LocalDate today = LocalDate.now(clock);
        LocalDate previousStart = habit.startDate();
        List<HabitSchedule> timeline = schedules.findAllByHabitId(id);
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
            HabitSchedule reset = schedules.save(new HabitSchedule(habit.id(), habit.startDate(), mask, active));
            return viewOf(habit, List.of(reset));
        }
        if (mask != ScheduleRule.latest(timeline).weekdaysMask()) {
            timeline = withChange(habit, timeline, afterTodayOrStart(habit, today), mask, active);
        }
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
    HabitView archive(long ownerId, long id) {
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
        timeline = withChange(habit, timeline, effectiveFrom, ScheduleRule.latest(timeline).weekdaysMask(), active);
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

    /**
     * Registra uma mudança a partir de {@code effectiveFrom}. Se já existir um trecho nessa data, ele é substituído
     * (ou removido caso seja redundante em relação ao trecho imediatamente anterior); trechos posteriores são removidos.
     */
    private List<HabitSchedule> withChange(Habit habit, List<HabitSchedule> timeline, LocalDate effectiveFrom,
                                           int mask, boolean active) {
        List<HabitSchedule> obsolete = timeline.stream()
                .filter(entry -> entry.effectiveFrom().isAfter(effectiveFrom))
                .toList();
        List<HabitSchedule> kept = timeline;
        if (!obsolete.isEmpty()) {
            schedules.deleteAll(obsolete);
            schedules.flush();
            kept = timeline.stream()
                    .filter(entry -> !entry.effectiveFrom().isAfter(effectiveFrom))
                    .toList();
        }
        HabitSchedule existing = kept.stream()
                .filter(entry -> entry.effectiveFrom().equals(effectiveFrom))
                .findFirst()
                .orElse(null);
        List<HabitSchedule> prior = kept.stream()
                .filter(entry -> entry.effectiveFrom().isBefore(effectiveFrom))
                .toList();
        if (!prior.isEmpty()) {
            HabitSchedule previous = ScheduleRule.latest(prior);
            if (previous.weekdaysMask() == mask && previous.active() == active) {
                if (existing != null) {
                    schedules.delete(existing);
                    schedules.flush();
                }
                return prior;
            }
        }
        if (existing != null) {
            existing.change(mask, active);
            return kept;
        }
        HabitSchedule created = schedules.save(new HabitSchedule(habit.id(), effectiveFrom, mask, active));
        return Stream.concat(kept.stream(), Stream.of(created)).toList();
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
        return habit.view(ScheduleRule.latest(List.copyOf(timeline)).weekdaysMask());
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
