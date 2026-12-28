package br.com.kairos.progress;

import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.MissedReason;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.journal.DailyCheckinView;
import br.com.kairos.journal.JournalService;
import br.com.kairos.task.TaskService;
import br.com.kairos.task.TaskView;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static br.com.kairos.activity.ActivityState.DONE;
import static br.com.kairos.activity.ActivityState.MISSED;

@Service
class InsightsService {
    private static final int MIN_RANKING_SAMPLE = 3;
    private static final int MIN_WEEKDAY_SAMPLE = 5;
    private static final int RANKING_SIZE = 10;
    private static final Comparator<Activity> NEWEST_FIRST = Comparator.comparing(Activity::date).reversed()
            .thenComparing(Activity::name, String.CASE_INSENSITIVE_ORDER);

    private final Clock clock;
    private final RoutineService routine;
    private final TaskService tasks;
    private final JournalService journal;
    private final JdbcClient jdbc;

    InsightsService(Clock clock, RoutineService routine, TaskService tasks, JournalService journal, JdbcClient jdbc) {
        this.clock = clock;
        this.routine = routine;
        this.tasks = tasks;
        this.journal = journal;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    Summary summarize(long ownerId, int days) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate to = now.toLocalDate();
        LocalDate from = to.minusDays(days - 1L);
        List<Activity> outcomes = new ArrayList<>();
        List<Activity> realized = new ArrayList<>();
        List<Activity> early = new ArrayList<>();
        int measuredTasks = 0;
        int lateTasks = 0;

        var habitDays = routine.progressItems(ownerId, from, to);
        habitDays.forEach((date, items) -> items.forEach(item -> {
            if (item.state() == DONE || item.state() == MISSED) {
                var activity = new Activity(Kind.HABIT, item.habitId(), item.name(), date, date,
                        item.state(), null, cleanCategory(item.category()));
                outcomes.add(activity);
                if (item.state() == DONE) {
                    realized.add(activity);
                    if (item.completedEarly()) {
                        early.add(activity);
                    }
                }
            }
        }));

        Set<Long> seenTaskIds = new HashSet<>();
        for (var task : tasks.progressItems(ownerId, from, to, now.toInstant())) {
            LocalDate scheduled = task.scheduledDate();
            String category = cleanCategory(task.category());
            if (inRange(scheduled, from, to) && (task.state() == DONE || task.state() == MISSED)) {
                outcomes.add(new Activity(Kind.TASK, task.id(), task.title(), scheduled, scheduled,
                        task.state(), null, category));
                seenTaskIds.add(task.id());
            }
            if (task.state() == DONE && task.completedAt() != null && !task.completedAt().isAfter(now.toInstant())) {
                LocalDate date = LocalDate.ofInstant(task.completedAt(), now.getZone());
                if (inRange(date, from, to)) {
                    var activity = new Activity(Kind.TASK, task.id(), task.title(), date, scheduled,
                            DONE, null, category);
                    realized.add(activity);
                    if (scheduled == null && seenTaskIds.add(task.id())) {
                        outcomes.add(activity);
                    }
                    if (task.punctuality() == TaskView.Punctuality.EARLY) {
                        early.add(activity);
                    }
                    if (task.punctuality() != null) {
                        measuredTasks++;
                        if (task.punctuality() == TaskView.Punctuality.LATE) {
                            lateTasks++;
                        }
                    }
                }
            }
        }

        // Tarefas sem data agendada marcadas explicitamente como não realizadas no período.
        List<TaskView> unscheduledMissed = tasks.unscheduledMissed(ownerId);
        if (!unscheduledMissed.isEmpty()) {
            Map<Long, LocalDate> missedDates = latestMissedDates(
                    unscheduledMissed.stream().map(TaskView::id).collect(Collectors.toSet()), now.getZone());
            for (var task : unscheduledMissed) {
                LocalDate missedDate = missedDates.get(task.id());
                if (inRange(missedDate, from, to) && seenTaskIds.add(task.id())) {
                    outcomes.add(new Activity(Kind.TASK, task.id(), task.title(), missedDate, null,
                            MISSED, null, cleanCategory(task.category())));
                }
            }
        }

        withReasons(outcomes, habitDates(habitDays));
        outcomes.sort(NEWEST_FIRST);
        early.sort(NEWEST_FIRST);
        int completed = (int) outcomes.stream().filter(item -> item.state() == DONE).count();
        Double completionRate = outcomes.isEmpty() ? null : 100.0 * completed / outcomes.size();
        BestStreak best = bestStreak(from, to, realized);
        List<CategoryInsight> categories = categories(outcomes);
        List<Weekday> weekdays = weekdays(outcomes);
        Records records = computeRecords(from, to, realized, best, weekdays, categories);
        List<DailyCheckinView> checkins = journal.checkinsInRange(ownerId, from, to);
        WellbeingCorrelation correlations = computeCorrelations(outcomes, checkins);

        var partial = new Summary(from, to, completionRate, completed, outcomes, early, best,
                reasons(outcomes), withoutReason(outcomes), difficulties(outcomes), weekdays,
                categories, records, correlations,
                InsightSuggestions.hasEnoughData(outcomes.size()), List.of());
        return partial.withSuggestions(InsightSuggestions.generate(partial, lateTasks, measuredTasks));
    }

    @Transactional(readOnly = true)
    HeatmapView heatmap(long ownerId, String mode, Integer requestedYear, Integer requestedMonth) {
        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        boolean annual = "year".equalsIgnoreCase(mode);
        int year = requestedYear == null ? today.getYear() : requestedYear;
        int month = requestedMonth == null ? today.getMonthValue() : requestedMonth;

        LocalDate gridStart;
        LocalDate gridEnd;
        if (annual) {
            gridStart = LocalDate.of(year, 1, 1);
            gridEnd = LocalDate.of(year, 12, 31);
        } else {
            YearMonth ym = YearMonth.of(year, month);
            gridStart = ym.atDay(1);
            gridEnd = ym.atEndOfMonth();
        }

        LocalDate queryEnd = gridEnd.isAfter(today) ? today : gridEnd;
        Map<LocalDate, DayCounter> counters = new HashMap<>();
        Map<LocalDate, DailyCheckinView> checkinsByDate = Map.of();

        if (!gridStart.isAfter(queryEnd)) {
            routine.progressItems(ownerId, gridStart, queryEnd).forEach((date, items) -> {
                DayCounter counter = counters.computeIfAbsent(date, ignored -> new DayCounter());
                for (var item : items) {
                    if (item.state() == DONE) {
                        counter.completed++;
                    } else if (item.state() == MISSED) {
                        counter.missed++;
                    } else if (item.state() == ActivityState.PENDING && item.scheduled()) {
                        counter.pending++;
                    }
                }
            });

            Set<Long> countedTasks = new HashSet<>();
            for (var task : tasks.progressItems(ownerId, gridStart, queryEnd, now.toInstant())) {
                LocalDate date = task.scheduledDate();
                if (date == null && task.state() == DONE && task.completedAt() != null) {
                    date = LocalDate.ofInstant(task.completedAt(), now.getZone());
                }
                if (inRange(date, gridStart, queryEnd) && countedTasks.add(task.id())) {
                    DayCounter counter = counters.computeIfAbsent(date, ignored -> new DayCounter());
                    if (task.state() == DONE) {
                        counter.completed++;
                    } else if (task.state() == MISSED) {
                        counter.missed++;
                    } else if (task.state() == ActivityState.PENDING) {
                        counter.pending++;
                    }
                }
            }

            List<TaskView> unscheduledMissed = tasks.unscheduledMissed(ownerId);
            if (!unscheduledMissed.isEmpty()) {
                Map<Long, LocalDate> missedDates = latestMissedDates(
                        unscheduledMissed.stream().map(TaskView::id).collect(Collectors.toSet()), now.getZone());
                for (var task : unscheduledMissed) {
                    LocalDate missedDate = missedDates.get(task.id());
                    if (inRange(missedDate, gridStart, queryEnd) && countedTasks.add(task.id())) {
                        counters.computeIfAbsent(missedDate, ignored -> new DayCounter()).missed++;
                    }
                }
            }

            if (!gridStart.isBefore(today.minusDays(730))) {
                checkinsByDate = journal.checkinsInRange(ownerId, gridStart, queryEnd).stream()
                        .collect(Collectors.toMap(DailyCheckinView::date, Function.identity(), (a, b) -> a));
            }
        }

        List<HeatmapDay> days = new ArrayList<>();
        int activeDays = 0;
        int completedCount = 0;
        int missedCount = 0;
        int perfectDays = 0;
        Streaks streak = new Streaks();

        for (LocalDate date = gridStart; !date.isAfter(gridEnd); date = date.plusDays(1)) {
            boolean future = date.isAfter(today);
            DayCounter counter = counters.get(date);
            int completed = counter == null ? 0 : counter.completed;
            int missed = counter == null ? 0 : counter.missed;
            int pending = counter == null ? 0 : counter.pending;
            int evaluated = completed + missed;
            int total = evaluated + pending;
            Double rate = total == 0 ? null : 100.0 * completed / total;
            int level = future ? 0 : intensityLevel(completed, total);
            DailyCheckinView checkin = checkinsByDate.get(date);

            if (!future) {
                completedCount += completed;
                missedCount += missed;
                if (completed > 0) {
                    activeDays++;
                }
                if (total > 0 && completed == total) {
                    perfectDays++;
                }
                streak.record(completed > 0, true);
            }

            days.add(new HeatmapDay(date, completed, missed, total, rate, level, future,
                    checkin == null ? null : checkin.mood(),
                    checkin == null ? null : checkin.energy()));
        }

        return new HeatmapView(annual ? "year" : "month", year, annual ? null : month,
                gridStart, gridEnd, days, activeDays, completedCount, missedCount, perfectDays,
                streak.summary().longest());
    }

    private static int intensityLevel(int completed, int total) {
        if (completed <= 0) {
            return 0;
        }
        if (total <= 0) {
            return 2;
        }
        double ratio = (double) completed / total;
        if (ratio >= 0.999) return 4;
        if (ratio >= 0.70) return 3;
        if (ratio >= 0.40) return 2;
        return 1;
    }

    private Map<Long, LocalDate> latestMissedDates(Set<Long> taskIds, java.time.ZoneId zone) {
        Map<Long, LocalDate> dates = new HashMap<>();
        if (taskIds.isEmpty()) {
            return dates;
        }
        jdbc.sql("SELECT task_id, changed_at FROM activity_state_change WHERE new_state = 'MISSED' "
                        + "AND task_id IN (:ids) ORDER BY id")
                .param("ids", taskIds)
                .query((row, number) -> {
                    OffsetDateTime at = row.getObject("changed_at", OffsetDateTime.class);
                    if (at != null) {
                        dates.put(row.getLong("task_id"), LocalDate.ofInstant(at.toInstant(), zone));
                    }
                    return 0;
                }).list();
        return dates;
    }

    /** Data original de cada ocorrência de hábito, pois a data exibida pode ser a data efetiva. */
    private static Map<String, LocalDate> habitDates(Map<LocalDate, List<br.com.kairos.habit.RoutineItem>> days) {
        Map<String, LocalDate> result = new HashMap<>();
        days.forEach((date, items) -> items.forEach(item -> result.put(item.habitId() + ":" + date,
                item.occurrenceDate() == null ? date : item.occurrenceDate())));
        return result;
    }

    /** Preenche o motivo mais recente das atividades não realizadas, usando o histórico já existente. */
    private void withReasons(List<Activity> outcomes, Map<String, LocalDate> occurrenceDates) {
        Set<Long> taskIds = new HashSet<>();
        Set<Long> habitIds = new HashSet<>();
        outcomes.stream().filter(activity -> activity.state() == MISSED)
                .forEach(activity -> (activity.kind() == Kind.TASK ? taskIds : habitIds).add(activity.id()));
        Map<Long, MissedReason> taskReasons = new HashMap<>();
        Map<String, MissedReason> habitReasons = new HashMap<>();
        if (!taskIds.isEmpty()) {
            jdbc.sql("SELECT task_id, reason FROM activity_state_change WHERE new_state = 'MISSED' "
                    + "AND task_id IN (:ids) ORDER BY id").param("ids", taskIds)
                    .query((row, number) -> {
                        String reason = row.getString("reason");
                        taskReasons.put(row.getLong("task_id"), reason == null ? null : MissedReason.valueOf(reason));
                        return 0;
                    }).list();
        }
        if (!habitIds.isEmpty()) {
            jdbc.sql("SELECT o.habit_id, o.occurrence_date, c.reason FROM activity_state_change c "
                    + "JOIN habit_occurrence o ON o.id = c.occurrence_id "
                    + "WHERE c.new_state = 'MISSED' AND o.habit_id IN (:ids) ORDER BY c.id").param("ids", habitIds)
                    .query((row, number) -> {
                        String reason = row.getString("reason");
                        habitReasons.put(row.getLong("habit_id") + ":" + row.getObject("occurrence_date", LocalDate.class),
                                reason == null ? null : MissedReason.valueOf(reason));
                        return 0;
                    }).list();
        }
        outcomes.replaceAll(activity -> {
            if (activity.state() != MISSED) {
                return activity;
            }
            if (activity.kind() == Kind.TASK) {
                return activity.withReason(taskReasons.get(activity.id()));
            }
            LocalDate original = occurrenceDates.getOrDefault(activity.id() + ":" + activity.date(), activity.date());
            return activity.withReason(habitReasons.get(activity.id() + ":" + original));
        });
    }

    private static List<ReasonCount> reasons(List<Activity> outcomes) {
        Map<MissedReason, List<Activity>> grouped = new LinkedHashMap<>();
        outcomes.stream().filter(activity -> activity.state() == MISSED && activity.reason() != null)
                .forEach(activity -> grouped.computeIfAbsent(activity.reason(), key -> new ArrayList<>()).add(activity));
        return grouped.entrySet().stream()
                .map(entry -> new ReasonCount(entry.getKey(), entry.getValue().size(), entry.getValue()))
                .sorted(Comparator.comparingInt(ReasonCount::count).reversed()
                        .thenComparing(ReasonCount::reason))
                .toList();
    }

    private static Group withoutReason(List<Activity> outcomes) {
        var activities = outcomes.stream()
                .filter(activity -> activity.state() == MISSED && activity.reason() == null).toList();
        return new Group(activities.size(), activities);
    }

    private static List<Difficulty> difficulties(List<Activity> outcomes) {
        Map<String, List<Activity>> grouped = new LinkedHashMap<>();
        outcomes.forEach(activity -> grouped.computeIfAbsent(activity.kind() + ":" + activity.id(),
                key -> new ArrayList<>()).add(activity));
        return grouped.values().stream().map(activities -> {
            int evaluated = activities.size();
            int missed = (int) activities.stream().filter(activity -> activity.state() == MISSED).count();
            var first = activities.getFirst();
            return new Difficulty(first.kind(), first.id(), first.name(), evaluated, missed,
                    100.0 * missed / evaluated, evaluated < MIN_RANKING_SAMPLE, activities);
        }).filter(item -> item.missed() > 0)
                .sorted(Comparator.comparingInt(Difficulty::missed).reversed()
                        .thenComparing(Comparator.comparingDouble(Difficulty::missedRate).reversed())
                        .thenComparing(Difficulty::name, String.CASE_INSENSITIVE_ORDER))
                .limit(RANKING_SIZE).toList();
    }

    private static List<CategoryInsight> categories(List<Activity> outcomes) {
        Map<String, String> displayNames = new HashMap<>();
        Map<String, List<Activity>> grouped = new LinkedHashMap<>();
        for (Activity activity : outcomes) {
            if (activity.category() == null) {
                continue;
            }
            String key = activity.category().toLowerCase(Locale.ROOT);
            displayNames.putIfAbsent(key, activity.category());
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(activity);
        }
        return grouped.entrySet().stream().map(entry -> {
            List<Activity> list = entry.getValue();
            int evaluated = list.size();
            int completed = (int) list.stream().filter(a -> a.state() == DONE).count();
            int missed = evaluated - completed;
            double rate = 100.0 * completed / evaluated;
            return new CategoryInsight(displayNames.get(entry.getKey()), evaluated, completed, missed,
                    rate, evaluated < MIN_RANKING_SAMPLE, list);
        }).sorted(Comparator.comparingDouble(CategoryInsight::completionRate).reversed()
                .thenComparing(Comparator.comparingInt(CategoryInsight::evaluated).reversed())
                .thenComparing(CategoryInsight::category, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static List<Weekday> weekdays(List<Activity> outcomes) {
        return java.util.Arrays.stream(DayOfWeek.values()).map(day -> {
            var activities = outcomes.stream().filter(activity -> activity.date().getDayOfWeek() == day).toList();
            int completed = (int) activities.stream().filter(activity -> activity.state() == DONE).count();
            Double rate = activities.isEmpty() ? null : 100.0 * completed / activities.size();
            return new Weekday(day, activities.size(), completed, rate, activities.size() < MIN_WEEKDAY_SAMPLE, activities);
        }).toList();
    }

    private static Records computeRecords(LocalDate from, LocalDate to, List<Activity> realized,
                                          BestStreak bestStreak, List<Weekday> weekdays,
                                          List<CategoryInsight> categories) {
        Set<LocalDate> activeDates = realized.stream().map(Activity::date).collect(Collectors.toSet());
        int currentStreak = 0;
        LocalDate cursor = to;
        if (!activeDates.contains(cursor)) {
            cursor = cursor.minusDays(1);
        }
        while (!cursor.isBefore(from) && activeDates.contains(cursor)) {
            currentStreak++;
            cursor = cursor.minusDays(1);
        }

        DayOfWeek bestWeekday = weekdays.stream()
                .filter(w -> w.evaluated() > 0 && w.completionRate() != null)
                .max(Comparator.comparingDouble(Weekday::completionRate)
                        .thenComparingInt(Weekday::completed))
                .map(Weekday::day).orElse(null);

        String topCategory = categories.stream()
                .filter(c -> c.completed() > 0)
                .findFirst()
                .map(CategoryInsight::category).orElse(null);

        return new Records(currentStreak, bestStreak.days(), activeDates.size(), realized.size(),
                bestWeekday, topCategory);
    }

    private static WellbeingCorrelation computeCorrelations(List<Activity> outcomes, List<DailyCheckinView> checkins) {
        if (checkins.isEmpty()) {
            return new WellbeingCorrelation(0, null, null, null, 0, null, 0, null, 0, null, 0, List.of());
        }
        Map<LocalDate, List<Activity>> byDay = outcomes.stream().collect(Collectors.groupingBy(Activity::date));

        double moodSum = 0;
        int moodCount = 0;
        double energySum = 0;
        int energyCount = 0;

        double highMoodRateSum = 0;
        int highMoodDays = 0;
        double lowMoodRateSum = 0;
        int lowMoodDays = 0;

        double highEnergyRateSum = 0;
        int highEnergyDays = 0;
        double lowEnergyRateSum = 0;
        int lowEnergyDays = 0;

        List<DailyCorrelationPoint> points = new ArrayList<>();
        for (DailyCheckinView checkin : checkins) {
            if (checkin.mood() != null) {
                moodSum += checkin.mood();
                moodCount++;
            }
            if (checkin.energy() != null) {
                energySum += checkin.energy();
                energyCount++;
            }
            List<Activity> dayActivities = byDay.getOrDefault(checkin.date(), List.of());
            int evaluated = dayActivities.size();
            int completed = (int) dayActivities.stream().filter(a -> a.state() == DONE).count();
            Double rate = evaluated == 0 ? null : 100.0 * completed / evaluated;

            if (rate != null) {
                if (checkin.mood() != null) {
                    if (checkin.mood() >= 4) {
                        highMoodRateSum += rate;
                        highMoodDays++;
                    } else if (checkin.mood() <= 2) {
                        lowMoodRateSum += rate;
                        lowMoodDays++;
                    }
                }
                if (checkin.energy() != null) {
                    if (checkin.energy() >= 4) {
                        highEnergyRateSum += rate;
                        highEnergyDays++;
                    } else if (checkin.energy() <= 2) {
                        lowEnergyRateSum += rate;
                        lowEnergyDays++;
                    }
                }
            }
            points.add(new DailyCorrelationPoint(checkin.date(), checkin.mood(), checkin.energy(),
                    completed, evaluated, rate));
        }

        return new WellbeingCorrelation(
                checkins.size(),
                moodCount == 0 ? null : moodSum / moodCount,
                energyCount == 0 ? null : energySum / energyCount,
                highMoodDays == 0 ? null : highMoodRateSum / highMoodDays, highMoodDays,
                lowMoodDays == 0 ? null : lowMoodRateSum / lowMoodDays, lowMoodDays,
                highEnergyDays == 0 ? null : highEnergyRateSum / highEnergyDays, highEnergyDays,
                lowEnergyDays == 0 ? null : lowEnergyRateSum / lowEnergyDays, lowEnergyDays,
                points
        );
    }

    private static boolean inRange(LocalDate date, LocalDate from, LocalDate to) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }

    private static String cleanCategory(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static BestStreak bestStreak(LocalDate from, LocalDate to, List<Activity> realized) {
        Map<LocalDate, List<Activity>> byDay = realized.stream().collect(Collectors.groupingBy(Activity::date));
        Streaks streaks = new Streaks();
        LocalDate end = null;
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            int previous = streaks.summary().longest();
            streaks.record(byDay.containsKey(date), true);
            if (streaks.summary().longest() > previous) {
                end = date;
            }
        }
        int longest = streaks.summary().longest();
        if (end == null) {
            return new BestStreak(null, null, 0, List.of());
        }
        LocalDate start = end.minusDays(longest - 1L);
        LocalDate bestEnd = end;
        return new BestStreak(start, end, longest, realized.stream()
                .filter(activity -> inRange(activity.date(), start, bestEnd)).sorted(NEWEST_FIRST).toList());
    }

    private static final class DayCounter {
        int completed;
        int missed;
        int pending;
    }

    enum Kind { HABIT, TASK }

    record Activity(Kind kind, long id, String name, LocalDate date, LocalDate scheduledDate, ActivityState state,
                    MissedReason reason, String category) {
        Activity(Kind kind, long id, String name, LocalDate date, LocalDate scheduledDate, ActivityState state,
                 MissedReason reason) {
            this(kind, id, name, date, scheduledDate, state, reason, null);
        }

        Activity withReason(MissedReason value) {
            return new Activity(kind, id, name, date, scheduledDate, state, value, category);
        }
    }

    record Group(int count, List<Activity> activities) {
    }

    record ReasonCount(MissedReason reason, int count, List<Activity> activities) {
    }

    record Difficulty(Kind kind, long id, String name, int evaluated, int missed, double missedRate,
                      boolean smallSample, List<Activity> activities) {
    }

    record CategoryInsight(String category, int evaluated, int completed, int missed, double completionRate,
                           boolean smallSample, List<Activity> activities) {
    }

    record Records(int currentStreakDays, int bestStreakDays, int activeDays, int totalCompleted,
                   DayOfWeek bestWeekday, String topCategory) {
    }

    record DailyCorrelationPoint(LocalDate date, Integer mood, Integer energy, int completed, int evaluated,
                                 Double completionRate) {
    }

    record WellbeingCorrelation(int checkinDays, Double avgMood, Double avgEnergy,
                                Double highMoodCompletionRate, int highMoodDays,
                                Double lowMoodCompletionRate, int lowMoodDays,
                                Double highEnergyCompletionRate, int highEnergyDays,
                                Double lowEnergyCompletionRate, int lowEnergyDays,
                                List<DailyCorrelationPoint> points) {
    }

    record Weekday(DayOfWeek day, int evaluated, int completed, Double completionRate, boolean smallSample,
                   List<Activity> activities) {
    }

    record BestStreak(LocalDate from, LocalDate to, int days, List<Activity> activities) {
    }

    record HeatmapDay(LocalDate date, int completed, int missed, int total, Double completionRate,
                      int level, boolean future, Integer mood, Integer energy) {
    }

    record HeatmapView(String mode, int year, Integer month, LocalDate from, LocalDate to,
                       List<HeatmapDay> days, int activeDays, int completedCount, int missedCount,
                       int perfectDays, int longestStreak) {
    }

    record Summary(LocalDate from, LocalDate to, Double completionRate, int completed, List<Activity> outcomes,
                   List<Activity> early, BestStreak bestStreak, List<ReasonCount> reasons, Group withoutReason,
                   List<Difficulty> difficulties, List<Weekday> weekdays,
                   List<CategoryInsight> categories, Records records, WellbeingCorrelation correlations,
                   boolean enoughDataForSuggestions, List<InsightSuggestions.Suggestion> suggestions) {
        Summary(LocalDate from, LocalDate to, Double completionRate, int completed, List<Activity> outcomes,
                List<Activity> early, BestStreak bestStreak, List<ReasonCount> reasons, Group withoutReason,
                List<Difficulty> difficulties, List<Weekday> weekdays, boolean enoughDataForSuggestions,
                List<InsightSuggestions.Suggestion> suggestions) {
            this(from, to, completionRate, completed, outcomes, early, bestStreak, reasons, withoutReason,
                    difficulties, weekdays, List.of(),
                    new Records(0, bestStreak.days(), 0, completed, null, null),
                    new WellbeingCorrelation(0, null, null, null, 0, null, 0, null, 0, null, 0, List.of()),
                    enoughDataForSuggestions, suggestions);
        }

        Summary withSuggestions(List<InsightSuggestions.Suggestion> value) {
            return new Summary(from, to, completionRate, completed, outcomes, early, bestStreak, reasons,
                    withoutReason, difficulties, weekdays, categories, records, correlations,
                    enoughDataForSuggestions, value);
        }
    }
}
