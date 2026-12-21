package br.com.kairos.goal;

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
@RequestMapping("/api/goals")
class GoalController {
    private final GoalService goals;

    GoalController(GoalService goals) {
        this.goals = goals;
    }

    @GetMapping
    List<GoalView> list(@AuthenticationPrincipal AccountPrincipal user,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return goals.list(user.accountId(), date);
    }

    @GetMapping("/{id}")
    GoalView find(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return goals.find(user.accountId(), id, date);
    }

    @PostMapping
    ResponseEntity<GoalView> create(@AuthenticationPrincipal AccountPrincipal user,
                                    @Valid @RequestBody GoalInput input) {
        GoalView created = goals.create(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/goals/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    GoalView update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                    @Valid @RequestBody GoalInput input) {
        return goals.update(user.accountId(), id, input);
    }

    @PostMapping("/{id}/archive")
    GoalView archive(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        return goals.archive(user.accountId(), id);
    }

    @GetMapping("/{id}/history")
    GoalHistoryView history(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                            @RequestParam(required = false) Integer periods,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return goals.history(user.accountId(), id, periods, from, to);
    }

    @PostMapping("/{id}/entries")
    ResponseEntity<GoalEntryView> addEntry(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                           @Valid @RequestBody GoalEntryInput input) {
        GoalEntryView created = goals.addManualEntry(user.accountId(), id, input);
        return ResponseEntity.created(URI.create("/api/goals/" + id + "/entries/" + created.id())).body(created);
    }

    @PutMapping("/{id}/entries/{entryId}")
    GoalEntryView updateEntry(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                              @PathVariable long entryId, @Valid @RequestBody GoalEntryInput input) {
        return goals.updateManualEntry(user.accountId(), id, entryId, input);
    }

    @DeleteMapping("/{id}/entries/{entryId}")
    ResponseEntity<Void> deleteEntry(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                     @PathVariable long entryId) {
        goals.deleteManualEntry(user.accountId(), id, entryId);
        return ResponseEntity.noContent().build();
    }
}
