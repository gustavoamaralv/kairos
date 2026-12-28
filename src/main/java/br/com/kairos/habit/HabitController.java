package br.com.kairos.habit;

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
@RequestMapping("/api/habits")
class HabitController {
    private final HabitService habits;
    private final RoutineService routine;

    HabitController(HabitService habits, RoutineService routine) {
        this.habits = habits;
        this.routine = routine;
    }

    @GetMapping
    List<HabitView> list(@AuthenticationPrincipal AccountPrincipal user) {
        return habits.list(user.accountId());
    }

    @GetMapping("/{id}")
    HabitView find(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return habits.find(user.accountId(), id);
    }

    @PostMapping
    ResponseEntity<HabitView> create(@AuthenticationPrincipal AccountPrincipal user,
                                     @Valid @RequestBody HabitInput input) {
        HabitView habit = habits.create(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/habits/" + habit.id())).body(habit);
    }

    @PutMapping("/{id}")
    HabitView update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                     @Valid @RequestBody HabitInput input) {
        return habits.update(user.accountId(), id, input);
    }

    @PostMapping("/{id}/pause")
    HabitView pause(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return habits.pause(user.accountId(), id);
    }

    @PostMapping("/{id}/resume")
    HabitView resume(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return habits.resume(user.accountId(), id);
    }

    @PostMapping("/{id}/archive")
    HabitView archive(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return habits.archive(user.accountId(), id);
    }

    @GetMapping("/{id}/history")
    List<HistoryEntry> history(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return routine.history(user.accountId(), id, from, to);
    }

    @PatchMapping("/{id}/occurrences/{date}")
    RoutineItem setCompletion(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                              @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                              LocalDate confirmedScheduledDate,
                              @Valid @RequestBody Completion input) {
        return routine.setCompletion(user.accountId(), id, date, input.completed(), confirmedScheduledDate);
    }

    @PatchMapping("/{id}/occurrences/{date}/state")
    RoutineItem changeState(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                            LocalDate confirmedScheduledDate,
                            @Valid @RequestBody StateChange input) {
        return routine.changeState(user.accountId(), id, date, input, confirmedScheduledDate);
    }

    @PatchMapping("/{id}/occurrences/{date}/observation")
    RoutineItem updateObservation(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                  @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                  @Valid @RequestBody ObservationInput input) {
        return routine.updateObservation(user.accountId(), id, date, input);
    }

    @DeleteMapping("/{id}/occurrences/{origin}")
    ResponseEntity<Void> deleteOccurrences(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                           @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate origin,
                                           @RequestParam HabitService.DeleteScope scope,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                           LocalDate selectedDate) {
        habits.deleteOccurrences(user.accountId(), id, origin, scope, selectedDate);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/occurrences/{date}/history")
    List<ActivityHistory.Entry> occurrenceHistory(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                                   @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return routine.occurrenceHistory(user.accountId(), id, date);
    }

    @GetMapping("/{id}/scheduling")
    HabitView configuration(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return habits.configuration(user.accountId(), id, date);
    }

    @PatchMapping("/{id}/occurrences/{origin}/scheduling")
    ResponseEntity<Void> editSchedule(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                     @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate origin,
                                     @Valid @RequestBody HabitScheduleEdit edit) {
        habits.editSchedule(user.accountId(), id, origin, edit);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/scheduling/history")
    List<ScheduleHistory.Entry> schedulingHistory(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return habits.schedulingHistory(user.accountId(), id, null);
    }

    @GetMapping("/{id}/occurrences/{origin}/scheduling/history")
    List<ScheduleHistory.Entry> occurrenceScheduleHistory(@AuthenticationPrincipal AccountPrincipal user,
                                                         @PathVariable long id,
                                                         @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                         LocalDate origin) {
        return habits.schedulingHistory(user.accountId(), id, origin);
    }

    record Completion(@NotNull(message = "Informe o estado de conclusão.") Boolean completed) {
    }
}
