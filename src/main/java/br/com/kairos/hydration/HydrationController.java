package br.com.kairos.hydration;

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
@RequestMapping("/api/hydration")
class HydrationController {
    private final HydrationService hydration;

    HydrationController(HydrationService hydration) {
        this.hydration = hydration;
    }

    @GetMapping
    HydrationDayView day(@AuthenticationPrincipal AccountPrincipal user,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return hydration.day(user.accountId(), date);
    }

    @PutMapping("/goal")
    HydrationDayView configureGoal(@AuthenticationPrincipal AccountPrincipal user,
                                   @Valid @RequestBody HydrationGoalInput input) {
        return hydration.configureGoal(user.accountId(), input);
    }

    @PostMapping("/entries")
    ResponseEntity<HydrationEntryView> addEntry(@AuthenticationPrincipal AccountPrincipal user,
                                                @Valid @RequestBody HydrationEntryInput input) {
        HydrationEntryView created = hydration.addEntry(user.accountId(), input);
        return ResponseEntity.created(URI.create("/api/hydration/entries/" + created.id())).body(created);
    }

    @PutMapping("/entries/{id}")
    HydrationEntryView updateEntry(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                                   @Valid @RequestBody HydrationEntryInput input) {
        return hydration.updateEntry(user.accountId(), id, input);
    }

    @DeleteMapping("/entries/{id}")
    ResponseEntity<Void> deleteEntry(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        hydration.deleteEntry(user.accountId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/history")
    List<HydrationHistoryDay> history(@AuthenticationPrincipal AccountPrincipal user,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return hydration.history(user.accountId(), from, to);
    }
}
