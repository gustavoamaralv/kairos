package br.com.kairos.habit;

import br.com.kairos.account.AccountPrincipal;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/routine")
class RoutineController {
    private final RoutineService routine;

    RoutineController(RoutineService routine) {
        this.routine = routine;
    }

    @GetMapping("/upcoming")
    List<RoutineView> upcoming(@AuthenticationPrincipal AccountPrincipal user) {
        return routine.upcoming(user.accountId());
    }

    @GetMapping("/range")
    List<RoutineView> range(@AuthenticationPrincipal AccountPrincipal user,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return routine.range(user.accountId(), from, to);
    }

    @GetMapping
    RoutineView day(@AuthenticationPrincipal AccountPrincipal user,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return routine.routine(user.accountId(), date);
    }
}
