package br.com.kairos.progress;

import br.com.kairos.account.AccountPrincipal;
import br.com.kairos.exercise.ExerciseService;
import br.com.kairos.goal.GoalService;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.hydration.HydrationHistoryDay;
import br.com.kairos.hydration.HydrationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
    private final HydrationService hydration;
    private final ExerciseService exercise;
    private final GoalService goals;

    ProgressController(Clock clock, RoutineService routine, HydrationService hydration,
                       ExerciseService exercise, GoalService goals) {
        this.clock = clock;
        this.routine = routine;
        this.hydration = hydration;
        this.exercise = exercise;
        this.goals = goals;
    }

    @GetMapping("/api/progress")
    Progress progress(@AuthenticationPrincipal AccountPrincipal user,
                      @RequestParam(defaultValue = "7") int days,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate today = LocalDate.now(clock);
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
        var exercises = exercise.progress(owner, start, end);
        Map<LocalDate, HydrationHistoryDay> water = hydration.history(owner, start, end).stream()
                .collect(Collectors.toMap(HydrationHistoryDay::date, Function.identity()));
        List<ActivityDay> activity = start.datesUntil(end.plusDays(1))
                .map(date -> new ActivityDay(date, habits.getOrDefault(date, NO_HABITS), water.get(date),
                        exercises.getOrDefault(date, NO_EXERCISES)))
                .toList();
        return new Progress(start, end, activity, goals.progress(owner, start, end));
    }

    private static ResponseStatusException invalidRange() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Use 7 ou 30 dias, ou informe duas datas nos últimos 730 dias, com até 366 dias e sem datas futuras.");
    }

    record ActivityDay(LocalDate date, RoutineService.HabitDay habits, HydrationHistoryDay water,
                       ExerciseService.ExerciseDay exercise) {
    }

    record Progress(LocalDate from, LocalDate to, List<ActivityDay> days, List<GoalService.GoalTrend> goals) {
    }
}
