package br.com.kairos.task;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional(readOnly = true)
class TaskService {
    private final TaskRepository tasks;

    TaskService(TaskRepository tasks) {
        this.tasks = tasks;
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
        Task task = ownedTask(ownerId, id);
        task.update(input);
        return task.view();
    }

    @Transactional
    TaskView setCompleted(long ownerId, long id, boolean completed) {
        Task task = ownedTask(ownerId, id);
        task.setCompleted(completed);
        return task.view();
    }

    @Transactional
    void delete(long ownerId, long id) {
        tasks.delete(ownedTask(ownerId, id));
    }

    private Task ownedTask(long ownerId, long id) {
        return tasks.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tarefa não encontrada."));
    }
}
