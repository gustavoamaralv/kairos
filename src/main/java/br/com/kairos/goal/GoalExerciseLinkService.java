package br.com.kairos.goal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Integração transacional entre exercícios físicos e metas compatíveis (duração ou quantidade de sessões),
 * garantindo atualização automática e impedindo contabilização duplicada.
 */
@Service
public class GoalExerciseLinkService {
    private final GoalRepository goals;
    private final GoalEntryRepository entries;
    private final Clock clock;

    GoalExerciseLinkService(GoalRepository goals, GoalEntryRepository entries, Clock clock) {
        this.goals = goals;
        this.entries = entries;
        this.clock = clock;
    }

    @Transactional
    public List<LinkedGoalSummary> syncExerciseLinks(long ownerId, long exerciseId, LocalDate exerciseDate,
                                                     int durationMinutes, String exerciseLabel,
                                                     List<Long> requestedGoalIds) {
        Set<Long> desiredIds = new LinkedHashSet<>();
        if (requestedGoalIds != null) {
            for (Long goalId : requestedGoalIds) {
                if (goalId == null || goalId <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificador de meta inválido.");
                }
                desiredIds.add(goalId);
            }
        }

        List<GoalEntry> existing = entries.findAllByExerciseId(exerciseId);
        Map<Long, GoalEntry> existingByGoal = existing.stream()
                .collect(Collectors.toMap(GoalEntry::goalId, Function.identity()));
        Set<Long> affectedIds = new LinkedHashSet<>(desiredIds);
        affectedIds.addAll(existingByGoal.keySet());
        if (affectedIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Goal> lockedGoals = goals.findAllForUpdateByOwnerIdAndIdInOrderByIdAsc(ownerId, affectedIds).stream()
                .collect(Collectors.toMap(Goal::id, Function.identity()));

        List<GoalEntry> toDelete = existing.stream()
                .filter(entry -> !desiredIds.contains(entry.goalId()))
                .toList();
        if (!toDelete.isEmpty()) {
            entries.deleteAll(toDelete);
            entries.flush();
        }

        if (desiredIds.isEmpty()) {
            return List.of();
        }

        String trimmedLabel = trimLabel(exerciseLabel);
        List<LinkedGoalSummary> linked = new ArrayList<>();
        for (Long goalId : desiredIds) {
            Goal goal = lockedGoals.get(goalId);
            if (goal == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Meta vinculada não encontrada.");
            }
            ExerciseGoalMetric metric = ExerciseGoalMetric.classify(goal.unit());
            if (!metric.isExerciseCompatible()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A meta \"" + goal.name() + "\" não é compatível com exercícios. "
                                + "Vincule apenas metas de minutos, horas ou sessões.");
            }
            GoalEntry current = existingByGoal.get(goalId);
            if (current == null && goal.status() == GoalStatus.ARCHIVED) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Não é possível vincular um exercício a uma meta arquivada.");
            }
            if (exerciseDate.isBefore(goal.startDate())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A data do exercício é anterior à data de início da meta \"" + goal.name() + "\".");
            }
            if (goal.status() == GoalStatus.ARCHIVED
                    && goal.archivedAt() != null
                    && exerciseDate.isAfter(goal.archivedAt())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A data do exercício é posterior ao arquivamento da meta \"" + goal.name() + "\".");
            }

            BigDecimal amount = metric.amountForExercise(durationMinutes);
            if (current != null) {
                current.updateFromExercise(exerciseDate, amount, trimmedLabel);
            } else {
                entries.save(GoalEntry.fromExercise(
                        goal.id(), exerciseId, exerciseDate, amount, trimmedLabel, clock.instant()));
            }
            linked.add(new LinkedGoalSummary(
                    goal.id(), goal.name(), goal.unit(), metric, GoalPeriod.displayAmount(amount)));
        }
        return linked;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<LinkedGoalSummary>> findLinkedGoalsByExerciseIds(Collection<Long> exerciseIds) {
        if (exerciseIds == null || exerciseIds.isEmpty()) {
            return Map.of();
        }
        List<GoalEntry> linkedEntries = entries.findAllByExerciseIdIn(exerciseIds);
        if (linkedEntries.isEmpty()) {
            return Map.of();
        }
        Set<Long> goalIds = linkedEntries.stream().map(GoalEntry::goalId).collect(Collectors.toSet());
        Map<Long, Goal> goalsById = goals.findAllByIdIn(goalIds).stream()
                .collect(Collectors.toMap(Goal::id, Function.identity()));

        Map<Long, List<LinkedGoalSummary>> result = new LinkedHashMap<>();
        linkedEntries.stream()
                .sorted(Comparator.comparingLong(GoalEntry::goalId))
                .forEach(entry -> {
                    Goal goal = goalsById.get(entry.goalId());
                    if (goal != null && entry.exerciseId() != null) {
                        result.computeIfAbsent(entry.exerciseId(), ignored -> new ArrayList<>())
                                .add(new LinkedGoalSummary(
                                        goal.id(),
                                        goal.name(),
                                        goal.unit(),
                                        ExerciseGoalMetric.classify(goal.unit()),
                                        GoalPeriod.displayAmount(entry.amount())));
                    }
                });
        return result;
    }

    private static String trimLabel(String label) {
        if (label == null || label.isBlank()) {
            return null;
        }
        String stripped = label.strip();
        return stripped.length() <= 500 ? stripped : stripped.substring(0, 500);
    }
}
