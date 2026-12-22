package br.com.kairos.habit;

import br.com.kairos.activity.ActivityState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/** Estado explícito de uma ocorrência. A linha permanece disponível para o histórico após a reabertura. */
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

    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ActivityState state = ActivityState.PENDING;

    protected HabitOccurrence() {
    }

    HabitOccurrence(long habitId, LocalDate occurrenceDate) {
        this.habitId = habitId;
        this.occurrenceDate = occurrenceDate;
    }

    long id() {
        return id;
    }

    ActivityState state() {
        return state;
    }

    void changeState(ActivityState state, Instant at) {
        if (state == ActivityState.DONE && this.state != state) {
            completedAt = at;
        }
        this.state = state;
    }

    long habitId() {
        return habitId;
    }

    LocalDate occurrenceDate() {
        return occurrenceDate;
    }
}
