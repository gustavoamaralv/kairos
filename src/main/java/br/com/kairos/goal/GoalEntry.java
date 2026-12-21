package br.com.kairos.goal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "goal_entry")
class GoalEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long goalId;

    @Column(nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal amount;

    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private GoalEntrySource source;

    @Column(updatable = false)
    private Long exerciseId;

    @Column(nullable = false, updatable = false)
    private Instant recordedAt;

    @Version
    private long version;

    protected GoalEntry() {
    }

    static GoalEntry manual(long goalId, LocalDate entryDate, BigDecimal amount, String notes, Instant recordedAt) {
        GoalEntry entry = new GoalEntry();
        entry.goalId = goalId;
        entry.entryDate = entryDate;
        entry.amount = amount.setScale(4, RoundingMode.HALF_UP);
        entry.notes = blankToNull(notes);
        entry.source = GoalEntrySource.MANUAL;
        entry.recordedAt = recordedAt;
        return entry;
    }

    static GoalEntry fromExercise(long goalId, long exerciseId, LocalDate entryDate, BigDecimal amount,
                                  String notes, Instant recordedAt) {
        GoalEntry entry = new GoalEntry();
        entry.goalId = goalId;
        entry.exerciseId = exerciseId;
        entry.entryDate = entryDate;
        entry.amount = amount.setScale(4, RoundingMode.HALF_UP);
        entry.notes = blankToNull(notes);
        entry.source = GoalEntrySource.EXERCISE;
        entry.recordedAt = recordedAt;
        return entry;
    }

    void updateManual(LocalDate entryDate, BigDecimal amount, String notes) {
        this.entryDate = entryDate;
        this.amount = amount.setScale(4, RoundingMode.HALF_UP);
        this.notes = blankToNull(notes);
    }

    void updateFromExercise(LocalDate entryDate, BigDecimal amount, String notes) {
        this.entryDate = entryDate;
        this.amount = amount.setScale(4, RoundingMode.HALF_UP);
        this.notes = blankToNull(notes);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    long id() {
        return id;
    }

    long goalId() {
        return goalId;
    }

    LocalDate entryDate() {
        return entryDate;
    }

    BigDecimal amount() {
        return amount;
    }

    String notes() {
        return notes;
    }

    GoalEntrySource source() {
        return source;
    }

    Long exerciseId() {
        return exerciseId;
    }

    Instant recordedAt() {
        return recordedAt;
    }
}
