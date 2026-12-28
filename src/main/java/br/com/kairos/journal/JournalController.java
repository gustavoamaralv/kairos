package br.com.kairos.journal;

import br.com.kairos.account.AccountPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/journal")
class JournalController {
    private final JournalService journal;

    JournalController(JournalService journal) {
        this.journal = journal;
    }

    @GetMapping("/checkins")
    List<DailyCheckinView> listCheckins(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return journal.checkinsInRange(account.accountId(), from, to);
    }

    @GetMapping("/checkins/{date}")
    DailyCheckinView getCheckin(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return journal.checkinForDate(account.accountId(), date);
    }

    @PutMapping("/checkins/{date}")
    DailyCheckinView saveCheckin(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody JournalService.CheckinInput input) {
        return journal.saveCheckin(account.accountId(), date, input);
    }

    @DeleteMapping("/checkins/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCheckin(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        journal.deleteCheckin(account.accountId(), date);
    }

    @GetMapping("/reviews")
    List<WeeklyReviewView> listReviews(@AuthenticationPrincipal AccountPrincipal account) {
        return journal.recentReviews(account.accountId());
    }

    @GetMapping("/reviews/{date}")
    WeeklyReviewView getReview(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return journal.reviewForWeek(account.accountId(), date);
    }

    @PutMapping("/reviews/{date}")
    WeeklyReviewView saveReview(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody JournalService.WeeklyReviewInput input) {
        return journal.saveWeeklyReview(account.accountId(), date, input);
    }
}
