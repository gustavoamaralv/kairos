package br.com.kairos.exercise;

import br.com.kairos.habit.Frequency;
import br.com.kairos.habit.HabitInput;
import br.com.kairos.habit.HabitService;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.task.TaskInput;
import br.com.kairos.task.TaskService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
class WorkoutPlanService {
    private final WorkoutPlanRepository plans;
    private final ExerciseEntryRepository entries;
    private final ExerciseService exerciseService;
    private final HabitService habitService;
    private final RoutineService routineService;
    private final TaskService taskService;
    private final Clock clock;

    WorkoutPlanService(WorkoutPlanRepository plans, ExerciseEntryRepository entries,
                       ExerciseService exerciseService, HabitService habitService,
                       RoutineService routineService, TaskService taskService, Clock clock) {
        this.plans = plans;
        this.entries = entries;
        this.exerciseService = exerciseService;
        this.habitService = habitService;
        this.routineService = routineService;
        this.taskService = taskService;
        this.clock = clock;
    }

    public record PlanInput(
            @NotBlank(message = "Informe o tipo de exercício.")
            @Pattern(regexp = "[^\\x00]*") @Size(max = 80) String exerciseType,
            @Pattern(regexp = "[^\\x00]*") @Size(max = 40) String category,
            @NotNull @Min(1) @Max(1440) Integer durationMinutes,
            LocalTime scheduledTime,
            @NotBlank String frequency,
            List<Integer> weekdays,
            LocalDate startDate,
            boolean showInRoutine,
            @Size(max = 20) List<Long> linkedGoalIds,
            @Pattern(regexp = "[^\\x00]*") @Size(max = 1000) String notes) {
    }

    public record PlanView(long id, String exerciseType, String category, int durationMinutes,
                           LocalTime scheduledTime, String frequency, List<Integer> weekdays,
                           LocalDate startDate, boolean showInRoutine, Long habitId, Long taskId,
                           List<Long> linkedGoalIds, String notes) {
        static PlanView from(WorkoutPlan p) {
            return new PlanView(p.id(), p.exerciseType(), p.category(), p.durationMinutes(),
                    p.scheduledTime(), p.frequency(), p.weekdayList(), p.startDate(),
                    p.showInRoutine(), p.habitId(), p.taskId(), p.linkedGoalIdList(), p.notes());
        }
    }

    public record DashboardView(int weekSessions, long weekMinutes, int weeklyStreak,
                                int scheduledWeeklySessions, List<PlanView> plans) {
    }

    @Transactional(readOnly = true)
    DashboardView dashboard(long ownerId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<ExerciseEntry> thisWeek = entries
                .findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(ownerId, weekStart, today);
        int weekSessions = thisWeek.size();
        long weekMinutes = thisWeek.stream().mapToLong(ExerciseEntry::durationMinutes).sum();

        int streak = 0;
        LocalDate cursor = weekStart;
        for (int i = 0; i < 52; i++) {
            LocalDate end = cursor.plusDays(6);
            if (end.isAfter(today)) end = today;
            boolean hasAny = !entries.findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(
                    ownerId, cursor, end).isEmpty();
            if (hasAny) {
                streak++;
            } else if (i > 0) {
                break;
            }
            cursor = cursor.minusWeeks(1);
        }

        List<PlanView> activePlans = plans.findAllByOwnerIdAndActiveTrueOrderByIdDesc(ownerId)
                .stream().map(PlanView::from).toList();
        int scheduledWeekly = activePlans.stream().mapToInt(p -> switch (p.frequency()) {
            case "DAILY" -> 7;
            case "WEEKLY" -> Math.max(1, p.weekdays().size());
            default -> 1;
        }).sum();

        return new DashboardView(weekSessions, weekMinutes, streak, scheduledWeekly, activePlans);
    }

    @Transactional
    PlanView create(long ownerId, PlanInput input) {
        String freq = input.frequency() == null ? "ONCE" : input.frequency().strip().toUpperCase();
        if (!freq.equals("ONCE") && !freq.equals("DAILY") && !freq.equals("WEEKLY")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Frequência inválida. Use ONCE, DAILY ou WEEKLY.");
        }
        List<Integer> weekdays = input.weekdays() == null ? List.of() : input.weekdays().stream().distinct().sorted().toList();
        if (freq.equals("WEEKLY") && (weekdays.isEmpty() || weekdays.stream().anyMatch(d -> d < 1 || d > 7))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione ao menos um dia da semana (1 a 7).");
        }
        LocalDate start = input.startDate() == null ? LocalDate.now(clock) : input.startDate();
        String category = input.category() == null || input.category().isBlank() ? "Exercício" : input.category().strip();

        Long habitId = null;
        Long taskId = null;
        if (input.showInRoutine()) {
            if (freq.equals("ONCE")) {
                var createdTask = taskService.create(ownerId, new TaskInput(
                        input.exerciseType().strip(), input.notes(), category,
                        start, input.scheduledTime(), input.durationMinutes(), null, null));
                taskId = createdTask.id();
            } else {
                Frequency habitFreq = freq.equals("DAILY") ? Frequency.DAILY : Frequency.WEEKLY;
                var createdHabit = habitService.create(ownerId, new HabitInput(
                        input.exerciseType().strip(), input.notes(), category,
                        input.scheduledTime(), input.durationMinutes(), start,
                        habitFreq, freq.equals("DAILY") ? List.of() : weekdays, null, null));
                habitId = createdHabit.id();
            }
        }

        WorkoutPlan saved = plans.save(new WorkoutPlan(
                ownerId, input.exerciseType(), category, input.durationMinutes(),
                input.scheduledTime(), freq, freq.equals("WEEKLY") ? weekdays : List.of(),
                start, input.showInRoutine(), habitId, taskId, input.linkedGoalIds(), input.notes()));
        return PlanView.from(saved);
    }

    @Transactional
    ExerciseView completeToday(long ownerId, long planId, LocalDate requestedDate) {
        WorkoutPlan plan = plans.findByIdAndOwnerIdAndActiveTrue(planId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Treino não encontrado."));
        LocalDate date = requestedDate == null ? LocalDate.now(clock) : requestedDate;
        ExerciseView logged = exerciseService.create(ownerId, new ExerciseInput(
                plan.exerciseType(), plan.category(), date, plan.durationMinutes(),
                plan.notes(), plan.linkedGoalIdList()));

        if (plan.habitId() != null) {
            try {
                routineService.setCompletion(ownerId, plan.habitId(), date, true, date);
            } catch (ResponseStatusException ignored) {
                // O hábito pode não estar agendado exatamente nesta data se concluído fora do dia programado.
            }
        } else if (plan.taskId() != null) {
            try {
                taskService.setCompleted(ownerId, plan.taskId(), true, plan.startDate());
            } catch (ResponseStatusException ignored) {
            }
        }
        return logged;
    }

    @Transactional
    PlanView update(long ownerId, long planId, PlanInput input) {
        WorkoutPlan plan = plans.findByIdAndOwnerIdAndActiveTrue(planId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Treino não encontrado."));
        String freq = input.frequency() == null ? "ONCE" : input.frequency().strip().toUpperCase();
        if (!freq.equals("ONCE") && !freq.equals("DAILY") && !freq.equals("WEEKLY")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Frequência inválida. Use ONCE, DAILY ou WEEKLY.");
        }
        List<Integer> weekdays = input.weekdays() == null ? List.of() : input.weekdays().stream().distinct().sorted().toList();
        if (freq.equals("WEEKLY") && (weekdays.isEmpty() || weekdays.stream().anyMatch(d -> d < 1 || d > 7))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione ao menos um dia da semana (1 a 7).");
        }
        LocalDate start = input.startDate() == null ? plan.startDate() : input.startDate();
        String category = input.category() == null || input.category().isBlank() ? "Exercício" : input.category().strip();
        plan.update(input.exerciseType(), category, input.durationMinutes(), input.scheduledTime(),
                freq, freq.equals("WEEKLY") ? weekdays : List.of(), start, input.showInRoutine(),
                input.linkedGoalIds(), input.notes());
        return PlanView.from(plan);
    }

    @Transactional
    void delete(long ownerId, long planId) {
        WorkoutPlan plan = plans.findByIdAndOwnerIdAndActiveTrue(planId, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Treino não encontrado."));
        plan.deactivate();
        if (plan.habitId() != null) {
            try {
                habitService.archive(ownerId, plan.habitId());
            } catch (ResponseStatusException ignored) {
            }
        }
    }
}
