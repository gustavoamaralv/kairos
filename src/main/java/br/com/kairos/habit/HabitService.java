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
 * Cadastro e ciclo de vida dos hábitos. Mudanças de recorrência, pausa e arquivamento criam um novo trecho na
 * linha do tempo a partir de hoje e nunca reescrevem o passado.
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
        Habit habit = ownedHabit(ownerId, id);
        requireNotArchived(habit);
        LocalDate today = LocalDate.now(clock);
        LocalDate previousStart = habit.startDate();
        boolean startChanged = !input.startDate().equals(previousStart);
        if (startChanged) {
            validateStartDate(input.startDate());
            if (occurrences.existsByHabitIdAndOccurrenceDateBefore(id, input.startDate())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Há registros anteriores à nova data de início. Escolha uma data até o primeiro registro.");
            }
            habit.startDate(input.startDate());
        }
        habit.update(input);
        List<HabitSchedule> timeline = schedules.findAllByHabitId(id);
        int mask = input.weekdaysMask();
        boolean active = habit.status() == HabitStatus.ACTIVE;
        if (startChanged && previousStart.isAfter(today)) {
            schedules.deleteAll(timeline);
            schedules.flush();
            HabitSchedule reset = schedules.save(new HabitSchedule(habit.id(), habit.startDate(), mask, active));
            return viewOf(habit, List.of(reset));
        }
        if ((startChanged && habit.startDate().isAfter(today))
                || mask != ScheduleRule.latest(timeline).weekdaysMask()) {
            timeline = withChange(habit, timeline, mask, active);
        }
        return viewOf(habit, timeline);
    }

    @Transactional
    HabitView pause(long ownerId, long id) {
        Habit habit = ownedHabit(ownerId, id);
        if (habit.status() != HabitStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Somente hábitos ativos podem ser pausados.");
        }
        return transition(habit, HabitStatus.PAUSED);
    }

    @Transactional
    HabitView resume(long ownerId, long id) {
        Habit habit = ownedHabit(ownerId, id);
        if (habit.status() != HabitStatus.PAUSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Somente hábitos pausados podem ser retomados.");
        }
        return transition(habit, HabitStatus.ACTIVE);
    }

    @Transactional
    HabitView archive(long ownerId, long id) {
        Habit habit = ownedHabit(ownerId, id);
        requireNotArchived(habit);
        return transition(habit, HabitStatus.ARCHIVED);
    }

    private HabitView transition(Habit habit, HabitStatus status) {
        List<HabitSchedule> timeline = schedules.findAllByHabitId(habit.id());
        habit.status(status);
        timeline = withChange(habit, timeline, ScheduleRule.latest(timeline).weekdaysMask(),
                status == HabitStatus.ACTIVE);
        return viewOf(habit, timeline);
    }

    /**
     * Registra a mudança a partir de hoje ou da data de início do hábito, o que for posterior.
     * Se já existir um trecho nessa data, ele é substituído; trechos posteriores são removidos.
     */
    private List<HabitSchedule> withChange(Habit habit, List<HabitSchedule> timeline, int mask, boolean active) {
        LocalDate today = LocalDate.now(clock);
        LocalDate effectiveFrom = today.isBefore(habit.startDate()) ? habit.startDate() : today;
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
        if (existing != null) {
            existing.change(mask, active);
            return kept;
        }
        HabitSchedule created = schedules.save(new HabitSchedule(habit.id(), effectiveFrom, mask, active));
        return Stream.concat(kept.stream(), Stream.of(created)).toList();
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

    private Habit ownedHabit(long ownerId, long id) {
        return habits.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hábito não encontrado."));
    }
}