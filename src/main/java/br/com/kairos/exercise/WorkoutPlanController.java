package br.com.kairos.exercise;

import br.com.kairos.account.AccountPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/workouts")
class WorkoutPlanController {
    private final WorkoutPlanService workouts;

    WorkoutPlanController(WorkoutPlanService workouts) {
        this.workouts = workouts;
    }

    @GetMapping
    WorkoutPlanService.DashboardView dashboard(@AuthenticationPrincipal AccountPrincipal user) {
        return workouts.dashboard(user.accountId());
    }

    @PostMapping
    ResponseEntity<WorkoutPlanService.PlanView> create(@AuthenticationPrincipal AccountPrincipal user,
                                                       @Valid @RequestBody WorkoutPlanService.PlanInput input) {
        var created = workouts.create(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/workouts/" + created.id())).body(created);
    }

    @PostMapping("/{id}/complete")
    ExerciseView complete(@AuthenticationPrincipal AccountPrincipal user,
                          @PathVariable long id,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return workouts.completeToday(user.accountId(), id, date);
    }

    @PutMapping("/{id}")
    WorkoutPlanService.PlanView update(@AuthenticationPrincipal AccountPrincipal user,
                                       @PathVariable long id,
                                       @Valid @RequestBody WorkoutPlanService.PlanInput input) {
        return workouts.update(user.accountId(), id, input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        workouts.delete(user.accountId(), id);
        return ResponseEntity.noContent().build();
    }
}
