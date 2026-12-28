package br.com.kairos.reminder;

import br.com.kairos.account.AccountPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reminders")
class ReminderController {
    private final ReminderService reminders;

    ReminderController(ReminderService reminders) {
        this.reminders = reminders;
    }

    @GetMapping
    ReminderService.RemindersDashboard dashboard(@AuthenticationPrincipal AccountPrincipal user) {
        return reminders.dashboard(user.accountId());
    }

    @GetMapping("/due")
    List<ReminderService.DueReminder> due(@AuthenticationPrincipal AccountPrincipal user) {
        return reminders.dueNow(user.accountId());
    }

    @PutMapping
    ReminderService.ReminderView upsert(@AuthenticationPrincipal AccountPrincipal user,
                                        @Valid @RequestBody ReminderService.ReminderInput input) {
        return reminders.upsert(user.accountId(), input);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id) {
        reminders.delete(user.accountId(), id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/preferences")
    ReminderService.PreferencesView preferences(@AuthenticationPrincipal AccountPrincipal user,
                                                @Valid @RequestBody ReminderService.PreferencesInput input) {
        return reminders.updatePreferences(user.accountId(), input);
    }
}
