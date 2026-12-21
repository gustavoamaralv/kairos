package br.com.kairos.exercise;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "exercise_entry")
class ExerciseEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, length = 80)
    private String exerciseType;

    @Column(length = 40)
    private String category;

    @Column(nullable = false)
    private LocalDate exerciseDate;

    @Column(nullable = false)
    private int durationMinutes;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false, updatable = false)
    private Instant recordedAt;

    @Version
    private long version;

    protected ExerciseEntry() {
    }

    ExerciseEntry(long ownerId, ExerciseInput input, Instant recordedAt) {
        this.ownerId = ownerId;
        this.recordedAt = recordedAt;
        update(input);
    }

    void update(ExerciseInput input) {
        this.exerciseType = input.exerciseType().strip();
        this.category = blankToNull(input.category());
        this.exerciseDate = input.exerciseDate();
        this.durationMinutes = input.durationMinutes();
        this.notes = blankToNull(input.notes());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    long id() {
        return id;
    }

    String exerciseType() {
        return exerciseType;
    }

    String category() {
        return category;
    }

    LocalDate exerciseDate() {
        return exerciseDate;
    }

    int durationMinutes() {
        return durationMinutes;
    }

    String notes() {
        return notes;
    }

    Instant recordedAt() {
        return recordedAt;
    }

    String labelForGoalEntry() {
        return category == null ? exerciseType : exerciseType + " (" + category + ")";
    }
}
