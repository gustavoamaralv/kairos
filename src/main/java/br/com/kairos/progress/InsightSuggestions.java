package br.com.kairos.progress;

import br.com.kairos.activity.MissedReason;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static br.com.kairos.activity.ActivityState.MISSED;

/**
 * Regras locais e determinísticas que transformam os indicadores existentes em, no máximo, três sugestões.
 * Não há chamadas externas, alterações automáticas nem interpretações psicológicas.
 */
final class InsightSuggestions {
    static final int MIN_OUTCOMES = 5;
    static final int MAX_SUGGESTIONS = 3;
    private static final int MIN_REASON_COUNT = 3;
    private static final double MIN_REASON_SHARE = 0.4;
    private static final int MIN_ITEM_EVALUATIONS = 3;
    private static final int MIN_ITEM_MISSES = 2;
    private static final double MIN_ITEM_MISS_RATE = 50.0;
    private static final int MIN_TIMING_SAMPLE = 3;
    private static final double MIN_LATE_SHARE = 0.4;
    private static final int MIN_WEEKDAY_EVALUATIONS = 5;
    private static final double MIN_WEEKDAY_GAP = 20.0;

    private static final Map<MissedReason, String> ACTIONS = Map.of(
            MissedReason.SEM_TEMPO, "Reserve um horário fixo e curto para essas atividades.",
            MissedReason.CANSACO, "Teste um horário em que você costuma ter mais disposição.",
            MissedReason.ESQUECIMENTO, "Associe a atividade a uma rotina que você já faz.",
            MissedReason.IMPREVISTO, "Deixe uma folga na agenda para imprevistos.",
            MissedReason.MUDANCA_PRIORIDADE, "Reveja se todas ainda precisam continuar na rotina.",
            MissedReason.PROCRASTINACAO, "Defina um primeiro passo de poucos minutos.",
            MissedReason.SEM_MOTIVACAO, "Reveja se a atividade ainda faz sentido ou reduza a meta.");
    private static final Map<MissedReason, String> LABELS = Map.of(
            MissedReason.SEM_TEMPO, "falta de tempo", MissedReason.CANSACO, "cansaço ou indisposição",
            MissedReason.ESQUECIMENTO, "esquecimento", MissedReason.IMPREVISTO, "imprevisto",
            MissedReason.MUDANCA_PRIORIDADE, "mudança de prioridade", MissedReason.PROCRASTINACAO, "procrastinação",
            MissedReason.SEM_MOTIVACAO, "falta de motivação");
    private static final Map<java.time.DayOfWeek, String> DAYS = Map.of(
            java.time.DayOfWeek.MONDAY, "segunda-feira", java.time.DayOfWeek.TUESDAY, "terça-feira",
            java.time.DayOfWeek.WEDNESDAY, "quarta-feira", java.time.DayOfWeek.THURSDAY, "quinta-feira",
            java.time.DayOfWeek.FRIDAY, "sexta-feira", java.time.DayOfWeek.SATURDAY, "sábado",
            java.time.DayOfWeek.SUNDAY, "domingo");

    private InsightSuggestions() {
    }

    record Suggestion(String title, String reason, String action) {
    }

    static boolean hasEnoughData(int outcomes) {
        return outcomes >= MIN_OUTCOMES;
    }

    static List<Suggestion> generate(InsightsService.Summary summary, int lateTasks, int measuredTasks) {
        List<Suggestion> result = new ArrayList<>();
        if (!hasEnoughData(summary.outcomes().size())) {
            return result;
        }
        int missed = (int) summary.outcomes().stream().filter(activity -> activity.state() == MISSED).count();
        recurringReason(summary, missed).ifPresent(result::add);
        difficultItem(summary).ifPresent(result::add);
        lateCompletions(lateTasks, measuredTasks).ifPresent(result::add);
        hardestWeekday(summary).ifPresent(result::add);
        return result.size() > MAX_SUGGESTIONS ? List.copyOf(result.subList(0, MAX_SUGGESTIONS)) : List.copyOf(result);
    }

    private static java.util.Optional<Suggestion> recurringReason(InsightsService.Summary summary, int missed) {
        return summary.reasons().stream().findFirst()
                .filter(top -> ACTIONS.containsKey(top.reason()) && top.count() >= MIN_REASON_COUNT
                        && top.count() >= MIN_REASON_SHARE * missed)
                .map(top -> new Suggestion("Motivo mais registrado",
                        "%d de %d não realizações citam %s.".formatted(top.count(), missed, LABELS.get(top.reason())),
                        ACTIONS.get(top.reason())));
    }

    private static java.util.Optional<Suggestion> difficultItem(InsightsService.Summary summary) {
        return summary.difficulties().stream()
                .filter(item -> item.evaluated() >= MIN_ITEM_EVALUATIONS && item.missed() >= MIN_ITEM_MISSES
                        && item.missedRate() >= MIN_ITEM_MISS_RATE)
                .findFirst()
                .map(item -> new Suggestion("Atividade com mais dificuldade",
                        "“%s” não foi realizada em %d de %d vezes."
                                .formatted(item.name(), item.missed(), item.evaluated()),
                        "Considere mudar o horário, dividir em passos menores ou reduzir a frequência."));
    }

    private static java.util.Optional<Suggestion> lateCompletions(int late, int measured) {
        if (measured < MIN_TIMING_SAMPLE || late < MIN_TIMING_SAMPLE || late < MIN_LATE_SHARE * measured) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new Suggestion("Tarefas concluídas após o horário",
                "%d de %d tarefas concluídas ficaram após o horário programado.".formatted(late, measured),
                "Programe essas tarefas um pouco mais tarde ou deixe uma folga antes delas."));
    }

    private static java.util.Optional<Suggestion> hardestWeekday(InsightsService.Summary summary) {
        Double overall = summary.completionRate();
        if (overall == null) {
            return java.util.Optional.empty();
        }
        return summary.weekdays().stream()
                .filter(day -> day.evaluated() >= MIN_WEEKDAY_EVALUATIONS && day.completionRate() != null
                        && day.completionRate() <= overall - MIN_WEEKDAY_GAP)
                .min(java.util.Comparator.comparingDouble(InsightsService.Weekday::completionRate))
                .map(day -> new Suggestion("Dia com menor conclusão",
                        "Em %s, %s das %d atividades foram concluídas, contra %s no período."
                                .formatted(DAYS.get(day.day()), percent(day.completionRate()), day.evaluated(),
                                        percent(overall)),
                        "Programe menos atividades nesse dia ou mantenha só as essenciais."));
    }

    private static String percent(double value) {
        return String.format(new Locale("pt", "BR"), "%.0f%%", value);
    }
}
