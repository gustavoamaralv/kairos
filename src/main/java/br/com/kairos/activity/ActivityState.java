package br.com.kairos.activity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum ActivityState {
    PENDING, DONE, MISSED, CANCELLED;

    @JsonCreator
    public static ActivityState parse(String value) {
        return valueOf(value);
    }
}
