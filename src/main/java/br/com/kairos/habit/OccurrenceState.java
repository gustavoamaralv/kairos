package br.com.kairos.habit;

/** Estado de uma ocorrência. Somente DONE é persistido; os demais são derivados da data. */
enum OccurrenceState {
    PENDING,
    DONE,
    MISSED
}
