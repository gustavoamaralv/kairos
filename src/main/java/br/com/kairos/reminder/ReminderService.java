package br.com.kairos.reminder;

import br.com.kairos.activity.ActivityState;
import br.com.kairos.habit.HabitService;
import br.com.kairos.habit.HabitStatus;
import br.com.kairos.habit.HabitView;
import br.com.kairos.habit.RoutineItem;
import br.com.kairos.habit.RoutineService;
import br.com.kairos.task.TaskService;
import br.com.kairos.task.TaskView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReminderService {
    private static final Set<Integer> ALLOWED_MINUTES = Set.of(5, 10, 60);

    private final ActivityReminderRepository reminders;
    private final ReminderPreferencesRepository preferences;
    private final TaskService tasks;
    private final HabitService habits;
    private final RoutineService routine;
    private final Clock clock;

    ReminderService(ActivityReminderRepository reminders, ReminderPreferencesRepository preferences,
                    TaskService tasks, HabitService habits, RoutineService routine, Clock clock) {
        this.reminders = reminders;
        this.preferences = preferences;
        this.tasks = tasks;
        this.habits = habits;
        this.routine = routine;
        this.clock = clock;
    }

    public record ReminderInput(
            @NotBlank String kind,
            @NotNull Long targetId,
            @NotNull Integer minutesBefore,
            Boolean enabled) {
    }

    public record PreferencesInput(boolean browserNotifications, boolean soundEnabled) {
    }

    public record PreferencesView(boolean browserNotifications, boolean soundEnabled) {
    }

    public record ReminderView(long id, String kind, long targetId, String title, String category,
                               LocalDate scheduledDate, LocalTime scheduledTime, int minutesBefore, boolean enabled) {
    }

    public record EligibleActivity(String kind, long targetId, String title, String category,
                                   LocalDate scheduledDate, LocalTime scheduledTime,
                                   Long reminderId, Integer minutesBefore, boolean enabled) {
    }

    public record RemindersDashboard(PreferencesView preferences, List<ReminderView> reminders,
                                     List<EligibleActivity> eligibleTasks, List<EligibleActivity> eligibleHabits) {
    }

    public record DueReminder(long reminderId, String kind, long targetId, String title, String category,
                              LocalDate scheduledDate, LocalTime scheduledTime,
                              int minutesBefore, long minutesRemaining, String triggerKey) {
    }

    @Transactional(readOnly = true)
    public RemindersDashboard dashboard(long ownerId) {
        PreferencesView pref = loadPreferences(ownerId);
        List<TaskView> allTasks = tasks.list(ownerId);
        List<HabitView> allHabits = habits.list(ownerId);
        Map<Long, TaskView> taskMap = allTasks.stream().collect(Collectors.toMap(TaskView::id, Function.identity()));
        Map<Long, HabitView> habitMap = allHabits.stream().collect(Collectors.toMap(HabitView::id, Function.identity()));

        List<ActivityReminder> saved = reminders.findAllByOwnerIdOrderByIdDesc(ownerId);
        Map<String, ActivityReminder> byKey = new HashMap<>();
        List<ReminderView> activeViews = new ArrayList<>();

        for (ActivityReminder r : saved) {
            byKey.put(r.kind() + ":" + r.targetId(), r);
            if ("TASK".equals(r.kind())) {
                TaskView t = taskMap.get(r.targetId());
                if (t != null) {
                    activeViews.add(new ReminderView(r.id(), "TASK", t.id(), t.title(), t.category(),
                            t.scheduledDate(), t.scheduledTime(), r.minutesBefore(), r.enabled()));
                }
            } else if ("HABIT".equals(r.kind())) {
                HabitView h = habitMap.get(r.targetId());
                if (h != null && h.status() != HabitStatus.ARCHIVED) {
                    activeViews.add(new ReminderView(r.id(), "HABIT", h.id(), h.name(), h.category(),
                            h.startDate(), h.scheduledTime(), r.minutesBefore(), r.enabled()));
                }
            }
        }

        List<EligibleActivity> eligibleTasks = allTasks.stream()
                .filter(t -> t.state() == ActivityState.PENDING && t.scheduledDate() != null && t.scheduledTime() != null)
                .map(t -> {
                    ActivityReminder r = byKey.get("TASK:" + t.id());
                    return new EligibleActivity("TASK", t.id(), t.title(), t.category(),
                            t.scheduledDate(), t.scheduledTime(),
                            r == null ? null : r.id(), r == null ? null : r.minutesBefore(), r != null && r.enabled());
                })
                .sorted(Comparator.comparing(EligibleActivity::scheduledDate)
                        .thenComparing(EligibleActivity::scheduledTime))
                .toList();

        List<EligibleActivity> eligibleHabits = allHabits.stream()
                .filter(h -> h.status() == HabitStatus.ACTIVE && h.scheduledTime() != null)
                .map(h -> {
                    ActivityReminder r = byKey.get("HABIT:" + h.id());
                    return new EligibleActivity("HABIT", h.id(), h.name(), h.category(),
                            h.startDate(), h.scheduledTime(),
                            r == null ? null : r.id(), r == null ? null : r.minutesBefore(), r != null && r.enabled());
                })
                .sorted(Comparator.comparing(EligibleActivity::scheduledTime)
                        .thenComparing(EligibleActivity::title, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new RemindersDashboard(pref, activeViews, eligibleTasks, eligibleHabits);
    }

    @Transactional
    public ReminderView upsert(long ownerId, ReminderInput input) {
        String kind = input.kind().strip().toUpperCase();
        if (!"TASK".equals(kind) && !"HABIT".equals(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo inválido. Use TASK ou HABIT.");
        }
        if (!ALLOWED_MINUTES.contains(input.minutesBefore())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Antecedência inválida. Escolha 5, 10 ou 60 minutos antes.");
        }
        boolean enabled = input.enabled() == null || input.enabled();

        String title;
        String category;
        LocalDate date;
        LocalTime time;
        if ("TASK".equals(kind)) {
            TaskView task = tasks.find(ownerId, input.targetId());
            if (task.scheduledDate() == null || task.scheduledTime() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A tarefa precisa ter data e horário programados para receber lembrete.");
            }
            title = task.title();
            category = task.category();
            date = task.scheduledDate();
            time = task.scheduledTime();
        } else {
            HabitView habit = habits.find(ownerId, input.targetId());
            if (habit.scheduledTime() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "O hábito precisa ter horário programado para receber lembrete.");
            }
            title = habit.name();
            category = habit.category();
            date = habit.startDate();
            time = habit.scheduledTime();
        }

        ActivityReminder entity = reminders.findByOwnerIdAndKindAndTargetId(ownerId, kind, input.targetId())
                .orElseGet(() -> new ActivityReminder(ownerId, kind, input.targetId(), input.minutesBefore(), enabled));
        entity.update(input.minutesBefore(), enabled);
        ActivityReminder saved = reminders.save(entity);
        return new ReminderView(saved.id(), kind, saved.targetId(), title, category, date, time,
                saved.minutesBefore(), saved.enabled());
    }

    @Transactional
    public void delete(long ownerId, long id) {
        ActivityReminder entity = reminders.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lembrete não encontrado."));
        reminders.delete(entity);
    }

    @Transactional
    public PreferencesView updatePreferences(long ownerId, PreferencesInput input) {
        ReminderPreferences pref = preferences.findById(ownerId).orElseGet(() -> new ReminderPreferences(ownerId));
        pref.update(input.browserNotifications(), input.soundEnabled());
        preferences.save(pref);
        return new PreferencesView(pref.browserNotifications(), pref.soundEnabled());
    }

    @Transactional(readOnly = true)
    public List<DueReminder> dueNow(long ownerId) {
        List<ActivityReminder> enabled = reminders.findAllByOwnerIdAndEnabledTrue(ownerId);
        if (enabled.isEmpty()) {
            return List.of();
        }
        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        LocalDate tomorrow = today.plusDays(1);

        Map<Long, ActivityReminder> taskReminders = new HashMap<>();
        Map<Long, ActivityReminder> habitReminders = new HashMap<>();
        for (ActivityReminder r : enabled) {
            if ("TASK".equals(r.kind())) taskReminders.put(r.targetId(), r);
            else if ("HABIT".equals(r.kind())) habitReminders.put(r.targetId(), r);
        }

        List<DueReminder> due = new ArrayList<>();

        if (!taskReminders.isEmpty()) {
            for (TaskView task : tasks.list(ownerId)) {
                ActivityReminder r = taskReminders.get(task.id());
                if (r == null || task.state() != ActivityState.PENDING
                        || task.scheduledDate() == null || task.scheduledTime() == null) {
                    continue;
                }
                if (task.scheduledDate().isBefore(today) || task.scheduledDate().isAfter(tomorrow)) {
                    continue;
                }
                checkAndAdd(due, r, "TASK", task.id(), task.title(), task.category(),
                        task.scheduledDate(), task.scheduledTime(), now);
            }
        }

        if (!habitReminders.isEmpty()) {
            Map<LocalDate, List<RoutineItem>> itemsByDate = routine.progressItems(ownerId, today, tomorrow);
            itemsByDate.forEach((date, items) -> {
                for (RoutineItem item : items) {
                    ActivityReminder r = habitReminders.get(item.habitId());
                    if (r == null || item.state() != ActivityState.PENDING || item.scheduledTime() == null) {
                        continue;
                    }
                    checkAndAdd(due, r, "HABIT", item.habitId(), item.name(), item.category(),
                            date, item.scheduledTime(), now);
                }
            });
        }

        due.sort(Comparator.comparing(DueReminder::scheduledDate).thenComparing(DueReminder::scheduledTime));
        return due;
    }

    private static void checkAndAdd(List<DueReminder> due, ActivityReminder reminder, String kind, long targetId,
                                    String title, String category, LocalDate date, LocalTime time, ZonedDateTime now) {
        ZonedDateTime scheduledAt = date.atTime(time).atZone(now.getZone());
        ZonedDateTime triggerAt = scheduledAt.minusMinutes(reminder.minutesBefore());
        // Dispara se agora está entre [triggerAt, scheduledAt + 1 min]
        if (!now.isBefore(triggerAt) && !now.isAfter(scheduledAt.plusMinutes(1))) {
            long seconds = Duration.between(now, scheduledAt).getSeconds();
            long remaining = seconds <= 0 ? 0 : (seconds + 59) / 60;
            String key = reminder.id() + ":" + date + ":" + time + ":" + reminder.minutesBefore();
            due.add(new DueReminder(reminder.id(), kind, targetId, title, category,
                    date, time, reminder.minutesBefore(), remaining, key));
        }
    }

    private PreferencesView loadPreferences(long ownerId) {
        return preferences.findById(ownerId)
                .map(p -> new PreferencesView(p.browserNotifications(), p.soundEnabled()))
                .orElse(new PreferencesView(true, true));
    }
}
