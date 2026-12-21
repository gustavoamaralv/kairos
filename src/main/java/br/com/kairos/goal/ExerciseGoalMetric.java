package br.com.kairos.goal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

/**
 * Classificação de unidades de metas para compatibilidade na edição e vinculação automática com exercícios físicos.
 */
public enum ExerciseGoalMetric {
    MINUTES,
    HOURS,
    SESSIONS,
    NONE;

    private static final Set<String> MINUTE_UNITS = Set.of("min", "min.", "minuto", "minutos");
    private static final Set<String> HOUR_UNITS = Set.of("h", "hr", "hrs", "hora", "horas");
    private static final Set<String> SESSION_UNITS = Set.of(
            "sessao", "sessoes", "treino", "treinos", "exercicio", "exercicios",
            "atividade", "atividades", "vez", "vezes");
    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);

    public static ExerciseGoalMetric classify(String unit) {
        String normalized = normalize(unit);
        if (MINUTE_UNITS.contains(normalized)) {
            return MINUTES;
        }
        if (HOUR_UNITS.contains(normalized)) {
            return HOURS;
        }
        if (SESSION_UNITS.contains(normalized)) {
            return SESSIONS;
        }
        return NONE;
    }

    public boolean isExerciseCompatible() {
        return this != NONE;
    }

    public BigDecimal amountForExercise(int durationMinutes) {
        return switch (this) {
            case MINUTES -> BigDecimal.valueOf(durationMinutes).setScale(4, RoundingMode.UNNECESSARY);
            case HOURS -> BigDecimal.valueOf(durationMinutes).divide(MINUTES_PER_HOUR, 4, RoundingMode.HALF_UP);
            case SESSIONS -> BigDecimal.ONE.setScale(4, RoundingMode.UNNECESSARY);
            case NONE -> throw new IllegalStateException("Meta incompatível com exercícios físicos.");
        };
    }

    /**
     * Verifica se uma nova unidade preserva o significado quantitativo dos registros já existentes.
     */
    public static boolean areCompatible(String currentUnit, String nextUnit) {
        ExerciseGoalMetric currentMetric = classify(currentUnit);
        ExerciseGoalMetric nextMetric = classify(nextUnit);
        if (currentMetric != NONE || nextMetric != NONE) {
            return currentMetric == nextMetric;
        }
        return canonicalCustom(normalize(currentUnit)).equals(canonicalCustom(normalize(nextUnit)));
    }

    static String normalize(String unit) {
        if (unit == null) {
            return "";
        }
        String collapsed = unit.strip().replaceAll("\\s+", " ");
        String stripped = Normalizer.normalize(collapsed, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return stripped.toLowerCase(Locale.ROOT);
    }

    private static String canonicalCustom(String normalized) {
        if (normalized.length() > 3 && normalized.endsWith("s") && !normalized.endsWith("ss")) {
            return normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
