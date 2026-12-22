package br.com.kairos.activity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum MissedReason {
    SEM_TEMPO, CANSACO, ESQUECIMENTO, IMPREVISTO, MUDANCA_PRIORIDADE, PROCRASTINACAO, SEM_MOTIVACAO, OUTRO;

    @JsonCreator
    public static MissedReason parse(String value) {
        return valueOf(value);
    }
}
