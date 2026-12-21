package br.com.kairos.exercise;

import br.com.kairos.goal.GoalExerciseLinkService;
import br.com.kairos.goal.LinkedGoalSummary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Cadastro, histórico e edição de exercícios físicos, com sincronização automática das metas compatíveis
 * vinculadas dentro da mesma transação.
 */
@Service
public class ExerciseService {
    private static final int PAST_WINDOW_DAYS = 730;
    private static final int HISTORY_MAX_DAYS = 366;

    private final ExerciseEntryRepository exercises;
    private final GoalExerciseLinkService goalLinks;
    private final Clock clock;

    ExerciseService(ExerciseEntryRepository exercises, GoalExerciseLinkService goalLinks, Clock clock) {
        this.exercises = exercises;
        this.goalLinks = goalLinks;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<ExerciseView> list(long ownerId, LocalDate date, LocalDate requestedFrom, LocalDate requestedTo) {
        LocalDate today = LocalDate.now(clock);
        List<ExerciseEntry> found;
        if (date != null) {
            if (date.isBefore(today.minusDays(PAST_WINDOW_DAYS)) || date.isAfter(today.plusDays(HISTORY_MAX_DAYS))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
            }
            found = exercises.findAllByOwnerIdAndExerciseDateOrderByIdDesc(ownerId, date);
        } else if (requestedFrom != null || requestedTo != null) {
            LocalDate to = requestedTo == null ? today : requestedTo;
            LocalDate from = requestedFrom == null ? to.minusDays(29) : requestedFrom;
            if (to.isAfter(today) || from.isAfter(to) || ChronoUnit.DAYS.between(from, to) >= HISTORY_MAX_DAYS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Informe um período até hoje, com no máximo 366 dias.");
            }
            found = exercises.findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(ownerId, from, to);
        } else {
            found = exercises.findAllByOwnerIdOrderByExerciseDateDescIdDesc(ownerId);
        }

        if (found.isEmpty()) {
            return List.of();
        }
        List<Long> ids = found.stream().map(ExerciseEntry::id).toList();
        Map<Long, List<LinkedGoalSummary>> linkedByExercise = goalLinks.findLinkedGoalsByExerciseIds(ids);
        return found.stream()
                .map(entry -> ExerciseView.from(entry, linkedByExercise.getOrDefault(entry.id(), List.of())))
                .toList();
    }

    public record ExerciseDay(int sessions, long minutes) {
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, ExerciseDay> progress(long ownerId, LocalDate from, LocalDate to) {
        Map<LocalDate, ExerciseDay> days = new java.util.HashMap<>();
        for (ExerciseEntry entry : exercises.findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(
                ownerId, from, to)) {
            days.merge(entry.exerciseDate(), new ExerciseDay(1, entry.durationMinutes()),
                    (left, right) -> new ExerciseDay(left.sessions() + right.sessions(), left.minutes() + right.minutes()));
        }
        return days;
    }

    @Transactional(readOnly = true)
    ExerciseView find(long ownerId, long id) {
        ExerciseEntry entry = ownedExercise(ownerId, id);
        Map<Long, List<LinkedGoalSummary>> linked = goalLinks.findLinkedGoalsByExerciseIds(List.of(id));
        return ExerciseView.from(entry, linked.getOrDefault(id, List.of()));
    }

    @Transactional
    ExerciseView create(long ownerId, ExerciseInput input) {
        LocalDate today = LocalDate.now(clock);
        validateExerciseDate(input.exerciseDate(), today);
        ExerciseEntry saved = exercises.save(new ExerciseEntry(ownerId, input, clock.instant()));
        List<LinkedGoalSummary> linked = goalLinks.syncExerciseLinks(
                ownerId, saved.id(), saved.exerciseDate(), saved.durationMinutes(),
                saved.labelForGoalEntry(), input.linkedGoalIds());
        return ExerciseView.from(saved, linked);
    }

    @Transactional
    ExerciseView update(long ownerId, long id, ExerciseInput input) {
        ExerciseEntry entry = ownedExerciseForUpdate(ownerId, id);
        LocalDate today = LocalDate.now(clock);
        validateExerciseDate(input.exerciseDate(), today);
        entry.update(input);
        List<LinkedGoalSummary> linked = goalLinks.syncExerciseLinks(
                ownerId, entry.id(), entry.exerciseDate(), entry.durationMinutes(),
                entry.labelForGoalEntry(), input.linkedGoalIds());
        return ExerciseView.from(entry, linked);
    }

    @Transactional
    void delete(long ownerId, long id) {
        ExerciseEntry entry = ownedExerciseForUpdate(ownerId, id);
        goalLinks.syncExerciseLinks(ownerId, id, entry.exerciseDate(), entry.durationMinutes(), null, List.of());
        exercises.delete(entry);
    }

    private ExerciseEntry ownedExerciseForUpdate(long ownerId, long id) {
        return exercises.findForUpdateByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exercício não encontrado."));
    }

    private ExerciseEntry ownedExercise(long ownerId, long id) {
        return exercises.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exercício não encontrado."));
    }

    private static void validateExerciseDate(LocalDate exerciseDate, LocalDate today) {
        if (exerciseDate.isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não é possível registrar exercício em uma data futura.");
        }
        if (exerciseDate.isBefore(today.minusDays(PAST_WINDOW_DAYS))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Data fora do período permitido.");
        }
    }
}
