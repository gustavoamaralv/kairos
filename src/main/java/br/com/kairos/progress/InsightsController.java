package br.com.kairos.progress;

import br.com.kairos.account.AccountPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class InsightsController {
    private final InsightsService insights;

    InsightsController(InsightsService insights) {
        this.insights = insights;
    }

    @GetMapping("/api/insights")
    InsightsService.Summary get(@AuthenticationPrincipal AccountPrincipal account,
                                @RequestParam(defaultValue = "7") int days) {
        if (days != 7 && days != 30 && days != 90) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use 7, 30 ou 90 dias.");
        }
        return insights.summarize(account.accountId(), days);
    }

    @GetMapping("/api/insights/heatmap")
    InsightsService.HeatmapView heatmap(@AuthenticationPrincipal AccountPrincipal account,
                                        @RequestParam(defaultValue = "month") String mode,
                                        @RequestParam(required = false) Integer year,
                                        @RequestParam(required = false) Integer month) {
        if (!"month".equalsIgnoreCase(mode) && !"year".equalsIgnoreCase(mode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use mode=month ou mode=year.");
        }
        if (year != null && (year < 2000 || year > 2100)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ano inválido.");
        }
        if (month != null && (month < 1 || month > 12)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mês inválido.");
        }
        return insights.heatmap(account.accountId(), mode, year, month);
    }
}
