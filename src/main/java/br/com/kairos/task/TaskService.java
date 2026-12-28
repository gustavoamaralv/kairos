package br.com.kairos.task;

import br.com.kairos.activity.ActivityHistory;
import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.ObservationInput;
import br.com.kairos.activity.StateChange;
import br.com.kairos.activity.ScheduleHistory;
import br.com.kairos.activity.ScheduleHistory.Programming;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static br.com.kairos.activity.ActivityHistory.Subject.TASK;

@Service
@Transactional(readOnly = true)
public class TaskService {
    private final TaskRepository tasks;
    private final ActivityHistory history;

    private final ScheduleHistory scheduling;
    private final Clock clock;

    TaskService(TaskRepository tasks, ActivityHistory history, ScheduleHistory scheduling, Clock clock) {
        this.tasks = tasks;
        this.history = history;
        this.scheduling = scheduling;
        this.clock = clock;
    }

    public List<TaskView> list(long ownerId) {
        return tasks.findAllByOwnerIdOrderByIdDesc(ownerId).stream().map(this::view).toList();
    }

    public List<TaskView> progressItems(long ownerId, LocalDate from, LocalDate to, Instant through) {
        Instant start = from.atStartOfDay(clock.getZone()).toInstant();
        return tasks.findForProgress(ownerId, from, to, start, through).stream().map(this::view).toList();
    }

    public List<TaskView> unscheduledMissed(long ownerId) {
        return tasks.findUnscheduledMissed(ownerId).stream().map(this::view).toList();
    }

    public TaskView find(long ownerId, long id) {
        return view(ownedTask(ownerId, id));
    }

    @Transactional
    public TaskView create(long ownerId, TaskInput input) {
        Task saved = tasks.save(new Task(ownerId, input));
        if (saved.isRecurring() && saved.recurrenceSeriesId() == null) {
            saved.assignSeriesId(saved.id());
        }
        return view(saved);
    }

    @Transactional
    TaskView update(long ownerId, long id, TaskInput input) {
        Task task = tasks.findLockedByIdAndOwnerId(id, ownerId).orElseThrow(TaskService::missingTask);
        TaskView current = view(task);
        Programming previous = new Programming(current.scheduledDate(), current.scheduledTime(), current.durationMinutes(), null);
        if (input.expectedSchedule() != null && !input.expectedSchedule().equals(previous)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A programação da tarefa mudou. Atualize e tente novamente.");
        }
        task.update(input);
        scheduling.record(ScheduleHistory.Subject.TASK, id, ScheduleHistory.Scope.INDIVIDUAL, previous,
                new Programming(input.scheduledDate(), input.scheduledTime(), input.durationMinutes(), null),
                input.observation());
        return view(task);
    }

    @Transactional
    public TaskView setCompleted(long ownerId, long id, boolean completed, LocalDate confirmedScheduledDate) {
        return changeState(ownerId, id, new StateChange(completed ? ActivityState.DONE : ActivityState.PENDING,
                null, null, null), confirmedScheduledDate);
    }

    @Transactional
    TaskView changeState(long ownerId, long id, StateChange change, LocalDate confirmedScheduledDate) {
        Task task = tasks.findLockedByIdAndOwnerId(id, ownerId).orElseThrow(TaskService::missingTask);
        change.validateFrom(task.state());
        var changedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var scheduledDate = task.scheduledDate();
        if (task.state() != ActivityState.DONE && change.state() == ActivityState.DONE && scheduledDate != null
                && scheduledDate.isAfter(LocalDate.ofInstant(changedAt, clock.getZone()))
                && !scheduledDate.equals(confirmedScheduledDate)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Confirme a conclusão para a data programada atual.");
        }
        ActivityState previousState = task.state();
        history.record(TASK, id, previousState, change, changedAt);
        task.changeState(change.state(), changedAt);
        if (change.state() == ActivityState.MISSED && (previousState == ActivityState.MISSED || change.details() != null)) {
            task.updateObservation(change.details());
        }
        if (task.isRecurring() && previousState == ActivityState.PENDING
                && (change.state() == ActivityState.DONE || change.state() == ActivityState.MISSED)) {
            long seriesId = task.recurrenceSeriesId() != null ? task.recurrenceSeriesId() : task.id();
            if (task.recurrenceSeriesId() == null) {
                task.assignSeriesId(seriesId);
            }
            LocalDate nextDate = task.nextScheduledDate(LocalDate.ofInstant(changedAt, clock.getZone()));
            if (nextDate != null && !tasks.existsByOwnerIdAndRecurrenceSeriesIdAndScheduledDate(ownerId, seriesId, nextDate)) {
                tasks.save(Task.nextOccurrence(task, nextDate));
            }
        }
        return view(task);
    }

    @Transactional
    TaskView updateObservation(long ownerId, long id, ObservationInput input) {
        Task task = tasks.findLockedByIdAndOwnerId(id, ownerId).orElseThrow(TaskService::missingTask);
        task.updateObservation(input.observation());
        if (task.state() == ActivityState.MISSED) {
            var latest = history.list(TASK, id).stream()
                    .filter(entry -> entry.newState() == ActivityState.MISSED)
                    .findFirst().orElse(null);
            history.record(TASK, id, ActivityState.MISSED,
                    new StateChange(ActivityState.MISSED, ActivityState.MISSED,
                            latest == null ? null : latest.reason(), input.observation()),
                    clock.instant().truncatedTo(ChronoUnit.MICROS));
        }
        return view(task);
    }

    private TaskView view(Task task) {
        return task.view(clock.getZone());
    }

    List<ActivityHistory.Entry> history(long ownerId, long id) {
        ownedTask(ownerId, id);
        return history.list(TASK, id);
    }

    List<ScheduleHistory.Entry> schedulingHistory(long ownerId, long id) {
        ownedTask(ownerId, id);
        return scheduling.list(ScheduleHistory.Subject.TASK, id);
    }

    @Transactional
    void delete(long ownerId, long id) {
        tasks.delete(ownedTask(ownerId, id));
    }

    private Task ownedTask(long ownerId, long id) {
        return tasks.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(TaskService::missingTask);
    }

    private static ResponseStatusException missingTask() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarefa não encontrada.");
    }
}
