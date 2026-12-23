package br.com.kairos.progress;

import br.com.kairos.account.AccountPrincipal;
import br.com.kairos.activity.ActivityState;
import br.com.kairos.exercise.ExerciseService;
import br.com.kairos.goal.GoalService;
import br.com.kairos.habit.RoutineItem;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.hydration.HydrationHistoryDay;
import br.com.kairos.hydration.HydrationService;
import br.com.kairos.task.TaskService;
import br.com.kairos.task.TaskView;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
class ProgressController {
    private static final int MAX_DAYS = 366;
    private static final int LOOKBACK_DAYS = 730;
    private static final RoutineService.HabitDay NO_HABITS = new RoutineService.HabitDay(0, 0, 0);
    private static final ExerciseService.ExerciseDay NO_EXERCISES = new ExerciseService.ExerciseDay(0, 0);

    private final Clock clock;
    private final RoutineService routine;
    private final TaskService tasks;
    private final HydrationService hydration;
    private final ExerciseService exercise;
    private final GoalService goals;

    ProgressController(Clock clock, RoutineService routine, TaskService tasks, HydrationService hydration,
                       ExerciseService exercise, GoalService goals) {
        this.clock = clock;
        this.routine = routine;
        this.tasks = tasks;
        this.hydration = hydration;
        this.exercise = exercise;
        this.goals = goals;
    }

    @GetMapping("/api/progress")
    Progress progress(@AuthenticationPrincipal AccountPrincipal user,
                      @RequestParam(defaultValue = "7") int days,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        if ((from == null) != (to == null) || (days != 7 && days != 30)) {
            throw invalidRange();
        }
        LocalDate start = from == null ? today.minusDays(days - 1L) : from;
        LocalDate end = to == null ? today : to;
        if (end.isAfter(today) || start.isBefore(today.minusDays(LOOKBACK_DAYS))
                || start.isAfter(end) || ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
            throw invalidRange();
        }

        long owner = user.accountId();
        var habits = routine.progress(owner, start, end);
        var habitItems = routine.progressItems(owner, start, end);
        var taskItems = tasks.progressItems(owner, start, end, now.toInstant());
        var exercises = exercise.progress(owner, start, end);
        Map<LocalDate, HydrationHistoryDay> water = hydration.history(owner, start, end).stream()
                .collect(Collectors.toMap(HydrationHistoryDay::date, Function.identity()));
        List<ActivityDay> activity = start.datesUntil(end.plusDays(1))
                .map(date -> new ActivityDay(date, habits.getOrDefault(date, NO_HABITS), water.get(date),
                        exercises.getOrDefault(date, NO_EXERCISES)))
                .toList();
        return new Progress(start, end, activity, goals.progress(owner, start, end),
                categoriesProgress(habitItems, taskItems, start, end, now));
    }

    private List<CategoryProgress> categoriesProgress(Map<LocalDate, List<RoutineItem>> habitItems,
                                                      List<TaskView> taskItems,
                                                      LocalDate start, LocalDate end, ZonedDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalTime time = now.toLocalTime();
        Map<String, CategoryAccumulator> grouped = new LinkedHashMap<>();

        habitItems.forEach((date, items) -> {
            for (RoutineItem item : items) {
                if (item.category() == null || item.category().isBlank() || item.state() == ActivityState.CANCELLED) {
                    continue;
                }
                boolean done = item.state() == ActivityState.DONE;
                boolean upcoming = date.equals(today) && item.scheduledTime() != null
                        && item.scheduledTime().isAfter(time) && item.state() == ActivityState.PENDING;
                if (!done && (!item.scheduled() || upcoming)) {
                    continue;
                }
                CategoryAccumulator acc = accumulator(grouped, item.category());
                acc.total++;
                if (done) {
                    acc.completed++;
                    acc.habitCompleted++;
                }
            }
        });

        for (TaskView task : taskItems) {
            if (task.category() == null || task.category().isBlank() || task.state() == ActivityState.CANCELLED) {
                continue;
            }
            LocalDate scheduled = task.scheduledDate();
            boolean scheduledInRange = scheduled != null && !scheduled.isBefore(start) && !scheduled.isAfter(end);
            LocalDate completedDate = task.state() == ActivityState.DONE && task.completedAt() != null
                    && !task.completedAt().isAfter(now.toInstant())
                    ? LocalDate.ofInstant(task.completedAt(), now.getZone()) : null;
            boolean completedInRange = completedDate != null && !completedDate.isBefore(start)
                    && !completedDate.isAfter(end);

            if (task.state() == ActivityState.DONE) {
                if (scheduledInRange || completedInRange) {
                    CategoryAccumulator acc = accumulator(grouped, task.category());
                    acc.total++;
                    acc.completed++;
                    acc.taskCompleted++;
                }
            } else if (scheduledInRange) {
                boolean upcoming = scheduled.equals(today) && task.scheduledTime() != null
                        && task.scheduledTime().isAfter(time) && task.state() == ActivityState.PENDING;
                if (!upcoming) {
                    CategoryAccumulator acc = accumulator(grouped, task.category());
                    acc.total++;
                }
            }
        }

        return grouped.values().stream()
                .filter(acc -> acc.total > 0)
                .map(CategoryAccumulator::toView)
                .sorted(Comparator.comparingInt(CategoryProgress::completed).reversed()
                        .thenComparing(Comparator.comparingDouble(CategoryProgress::percentage).reversed())
                        .thenComparing(CategoryProgress::category, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static CategoryAccumulator accumulator(Map<String, CategoryAccumulator> grouped, String rawCategory) {
        String clean = rawCategory.strip();
        String key = clean.toLowerCase(Locale.ROOT);
        return grouped.computeIfAbsent(key, ignored -> new CategoryAccumulator(clean));
    }

    private static final class CategoryAccumulator {
        private final String category;
        private int completed;
        private int total;
        private int habitCompleted;
        private int taskCompleted;

        CategoryAccumulator(String category) {
            this.category = category;
        }

        CategoryProgress toView() {
            double pct = BigDecimal.valueOf(completed * 100.0 / total)
                    .setScale(1, RoundingMode.HALF_UP).doubleValue();
            return new CategoryProgress(category, completed, total, habitCompleted, taskCompleted, pct);
        }
    }

    private static ResponseStatusException invalidRange() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Use 7 ou 30 dias, ou informe duas datas nos últimos 730 dias, com até 366 dias e sem datas futuras.");
    }

    record CategoryProgress(String category, int completed, int total, int habitCompleted, int taskCompleted,
                            double percentage) {
    }

    record ActivityDay(LocalDate date, RoutineService.HabitDay habits, HydrationHistoryDay water,
                       ExerciseService.ExerciseDay exercise) {
    }

    record Progress(LocalDate from, LocalDate to, List<ActivityDay> days, List<GoalService.GoalTrend> goals,
                    List<CategoryProgress> categories) {
    }
}
