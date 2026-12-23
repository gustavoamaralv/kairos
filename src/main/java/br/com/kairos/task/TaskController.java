package br.com.kairos.task;

import br.com.kairos.account.AccountPrincipal;
import br.com.kairos.activity.ActivityHistory;
import br.com.kairos.activity.ObservationInput;
import br.com.kairos.activity.StateChange;
import br.com.kairos.activity.ScheduleHistory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
class TaskController {
    private final TaskService tasks;

    TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @GetMapping
    List<TaskView> list(@AuthenticationPrincipal AccountPrincipal user) {
        return tasks.list(user.accountId());
    }

    @GetMapping("/{id}")
    TaskView find(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return tasks.find(user.accountId(), id);
    }

    @PostMapping
    ResponseEntity<TaskView> create(@AuthenticationPrincipal AccountPrincipal user, @Valid @RequestBody TaskInput input) {
        TaskView task = tasks.create(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @PutMapping("/{id}")
    TaskView update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                    @Valid @RequestBody TaskInput input) {
        return tasks.update(user.accountId(), id, input);
    }

    @PatchMapping("/{id}/completion")
    TaskView setCompleted(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                          @Valid @RequestBody Completion input,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                          LocalDate confirmedScheduledDate) {
        return tasks.setCompleted(user.accountId(), id, input.completed(), confirmedScheduledDate);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        tasks.delete(user.accountId(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/state")
    TaskView changeState(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                         @Valid @RequestBody StateChange input,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                         LocalDate confirmedScheduledDate) {
        return tasks.changeState(user.accountId(), id, input, confirmedScheduledDate);
    }

    @PatchMapping("/{id}/observation")
    TaskView updateObservation(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                               @Valid @RequestBody ObservationInput input) {
        return tasks.updateObservation(user.accountId(), id, input);
    }

    @GetMapping("/{id}/history")
    List<ActivityHistory.Entry> history(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return tasks.history(user.accountId(), id);
    }

    @GetMapping("/{id}/scheduling/history")
    List<ScheduleHistory.Entry> schedulingHistory(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return tasks.schedulingHistory(user.accountId(), id);
    }

    record Completion(@NotNull(message = "Informe o estado de conclusão.") Boolean completed) {
    }
}
