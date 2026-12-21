package br.com.kairos.habit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/** Registro de um hábito realizado em uma data. A reabertura remove o registro. */
@Entity
@Table(name = "habit_occurrence")
class HabitOccurrence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long habitId;

    @Column(nullable = false, updatable = false)
    private LocalDate occurrenceDate;

    @Column(nullable = false, updatable = false)
    private Instant completedAt;

    protected HabitOccurrence() {
    }

    HabitOccurrence(long habitId, LocalDate occurrenceDate, Instant completedAt) {
        this.habitId = habitId;
        this.occurrenceDate = occurrenceDate;
        this.completedAt = completedAt;
    }

    long habitId() {
        return habitId;
    }

    LocalDate occurrenceDate() {
        return occurrenceDate;
    }
}
