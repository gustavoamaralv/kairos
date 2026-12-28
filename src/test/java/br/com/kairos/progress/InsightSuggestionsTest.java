package br.com.kairos.progress;

import br.com.kairos.activity.ActivityState;
import br.com.kairos.activity.MissedReason;
import br.com.kairos.progress.InsightsService.Activity;
import br.com.kairos.progress.InsightsService.BestStreak;
import br.com.kairos.progress.InsightsService.Difficulty;
import br.com.kairos.progress.InsightsService.Group;
import br.com.kairos.progress.InsightsService.Kind;
import br.com.kairos.progress.InsightsService.ReasonCount;
import br.com.kairos.progress.InsightsService.Summary;
import br.com.kairos.progress.InsightsService.Weekday;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InsightSuggestionsTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);

    private static List<Activity> outcomes(int done, int missed) {
        List<Activity> list = new ArrayList<>();
        for (int i = 0; i < done; i++) {
            list.add(new Activity(Kind.TASK, i, "Feita " + i, DAY, DAY, ActivityState.DONE, null));
        }
        for (int i = 0; i < missed; i++) {
            list.add(new Activity(Kind.TASK, 100 + i, "Perdida " + i, DAY, DAY, ActivityState.MISSED,
                    MissedReason.SEM_TEMPO));
        }
        return list;
    }

    private static List<Weekday> weekdays(double mondayRate, int mondayEvaluated) {
        return java.util.Arrays.stream(DayOfWeek.values()).map(day -> day == DayOfWeek.MONDAY
                ? new Weekday(day, mondayEvaluated, 0, mondayRate, false, List.of())
                : new Weekday(day, 0, 0, null, true, List.of())).toList();
    }

    private static Summary summary(List<Activity> outcomes, List<ReasonCount> reasons, List<Difficulty> difficulties,
                                   List<Weekday> weekdays) {
        long done = outcomes.stream().filter(activity -> activity.state() == ActivityState.DONE).count();
        Double rate = outcomes.isEmpty() ? null : 100.0 * done / outcomes.size();
        return new Summary(DAY, DAY, rate, (int) done, outcomes, List.of(), new BestStreak(null, null, 0, List.of()),
                reasons, new Group(0, List.of()), difficulties, weekdays, InsightSuggestions.hasEnoughData(outcomes.size()),
                List.of());
    }

    @Test
    void dadosInsuficientesNaoGeramSugestoes() {
        var data = summary(outcomes(0, 4), List.of(new ReasonCount(MissedReason.SEM_TEMPO, 4, List.of())),
                List.of(), weekdays(0, 4));
        assertThat(InsightSuggestions.generate(data, 4, 4)).isEmpty();
        assertThat(data.enoughDataForSuggestions()).isFalse();
    }

    @Test
    void limitaATresSugestoesNaOrdemDePrioridade() {
        var data = summary(outcomes(6, 6), List.of(new ReasonCount(MissedReason.SEM_TEMPO, 6, List.of())),
                List.of(new Difficulty(Kind.HABIT, 1, "Leitura", 5, 4, 80.0, false, List.of())), weekdays(0, 6));
        var suggestions = InsightSuggestions.generate(data, 4, 6);
        assertThat(suggestions).extracting(InsightSuggestions.Suggestion::title).containsExactly(
                "Motivo mais registrado", "Atividade com mais dificuldade", "Tarefas concluídas após o horário");
    }

    @Test
    void amostrasPequenasEMotivoOutroNaoGeramSugestoes() {
        var data = summary(outcomes(6, 3), List.of(new ReasonCount(MissedReason.OUTRO, 3, List.of())),
                List.of(new Difficulty(Kind.TASK, 1, "Única", 1, 1, 100.0, true, List.of())), weekdays(0, 4));
        assertThat(InsightSuggestions.generate(data, 1, 2)).isEmpty();
    }

    @Test
    void diaDaSemanaSoApareceComAmostraEDiferencaRelevantes() {
        var data = summary(outcomes(8, 4), List.of(), List.of(), weekdays(0, 5));
        var suggestions = InsightSuggestions.generate(data, 0, 0);
        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.get(0).reason()).contains("segunda-feira").contains("0%").contains("67%");
    }
}
