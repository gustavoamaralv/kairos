package br.com.kairos.progress;

import br.com.kairos.account.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/activity-insights/{kind}/{subjectId}")
class ActivityInsightsController {
    private final ActivityInsights insights;

    ActivityInsightsController(ActivityInsights insights) {
        this.insights = insights;
    }

    @GetMapping
    ActivityInsights.Insights get(@AuthenticationPrincipal AccountPrincipal account, @PathVariable ReflectionKind kind,
                                  @PathVariable long subjectId) {
        return insights.get(account.accountId(), kind, subjectId);
    }

    @PutMapping("/notes/{date}")
    ActivityReflection.View save(@AuthenticationPrincipal AccountPrincipal account, @PathVariable ReflectionKind kind,
                                 @PathVariable long subjectId,
                                 @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                 @Valid @RequestBody Input input) {
        return insights.save(account.accountId(), kind, subjectId, date, input.reason(), input.details());
    }

    @DeleteMapping("/notes/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccountPrincipal account, @PathVariable ReflectionKind kind,
                @PathVariable long subjectId,
                @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        insights.delete(account.accountId(), kind, subjectId, date);
    }

    record Input(@NotNull ReflectionReason reason,
                 @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String details) {
    }
}
