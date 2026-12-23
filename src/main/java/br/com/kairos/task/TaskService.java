package br.com.kairos.task;

import br.com.kairos.activity.ActivityHistory;
import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.StateChange;
import br.com.kairos.activity.ScheduleHistory;
import br.com.kairos.activity.ScheduleHistory.Programming;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static br.com.kairos.activity.ActivityHistory.Subject.TASK;

@Service
@Transactional(readOnly = true)
class TaskService {
    private final TaskRepository tasks;
    private final ActivityHistory history;

    private final ScheduleHistory scheduling;

    TaskService(TaskRepository tasks, ActivityHistory history, ScheduleHistory scheduling) {
        this.tasks = tasks;
        this.history = history;
        this.scheduling = scheduling;
    }

    List<TaskView> list(long ownerId) {
        return tasks.findAllByOwnerIdOrderByIdDesc(ownerId).stream().map(Task::view).toList();
    }

    TaskView find(long ownerId, long id) {
        return ownedTask(ownerId, id).view();
    }

    @Transactional
    TaskView create(long ownerId, TaskInput input) {
        return tasks.save(new Task(ownerId, input)).view();
    }

    @Transactional
    TaskView update(long ownerId, long id, TaskInput input) {
        Task task = tasks.findLockedByIdAndOwnerId(id, ownerId).orElseThrow(TaskService::missingTask);
        TaskView current = task.view();
        Programming previous = new Programming(current.scheduledDate(), current.scheduledTime(), current.durationMinutes(), null);
        if (input.expectedSchedule() != null && !input.expectedSchedule().equals(previous)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A programação da tarefa mudou. Atualize e tente novamente.");
        }
        task.update(input);
        scheduling.record(ScheduleHistory.Subject.TASK, id, ScheduleHistory.Scope.INDIVIDUAL, previous,
                new Programming(input.scheduledDate(), input.scheduledTime(), input.durationMinutes(), null),
                input.observation());
        return task.view();
    }

    @Transactional
    TaskView setCompleted(long ownerId, long id, boolean completed) {
        return changeState(ownerId, id, new StateChange(completed ? ActivityState.DONE : ActivityState.PENDING,
                null, null, null));
    }

    @Transactional
    TaskView changeState(long ownerId, long id, StateChange change) {
        Task task = tasks.findLockedByIdAndOwnerId(id, ownerId).orElseThrow(TaskService::missingTask);
        change.validateFrom(task.state());
        history.record(TASK, id, task.state(), change);
        task.changeState(change.state());
        return task.view();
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
