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
import java.util.List;

@RestController
@RequestMapping("/api/exercises")
class ExerciseController {
    private final ExerciseService exercises;

    ExerciseController(ExerciseService exercises) {
        this.exercises = exercises;
    }

    @GetMapping
    List<ExerciseView> list(@AuthenticationPrincipal AccountPrincipal user,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return exercises.list(user.accountId(), date, from, to);
    }

    @GetMapping("/{id}")
    ExerciseView find(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return exercises.find(user.accountId(), id);
    }

    @PostMapping
    ResponseEntity<ExerciseView> create(@AuthenticationPrincipal AccountPrincipal user,
                                        @Valid @RequestBody ExerciseInput input) {
        ExerciseView created = exercises.create(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/exercises/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    ExerciseView update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                        @Valid @RequestBody ExerciseInput input) {
        return exercises.update(user.accountId(), id, input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        exercises.delete(user.accountId(), id);
        return ResponseEntity.noContent().build();
    }
}
