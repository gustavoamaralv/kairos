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
import java.time.LocalTime;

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

    @Column(nullable = false)
    private LocalDate effectiveDate;
    @Column(nullable = false)
    private boolean scheduleException;
    private LocalTime scheduledTime;
    private Integer durationMinutes;

    @Column(length = 500)
    private String observation;

    @Column(nullable = false)
    private boolean deleted;

    private Instant completedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ActivityState state = ActivityState.PENDING;

    protected HabitOccurrence() {
    }

    HabitOccurrence(long habitId, LocalDate occurrenceDate) {
        this.habitId = habitId;
        this.occurrenceDate = occurrenceDate;
        this.effectiveDate = occurrenceDate;
    }

    long id() {
        return id;
    }

    ActivityState state() {
        return state;
    }

    Instant completedAt() {
        return completedAt;
    }

    void changeState(ActivityState state, Instant at) {
        if (state == ActivityState.DONE && this.state != state) {
            completedAt = at;
        } else if (state != ActivityState.DONE) {
            completedAt = null;
        }
        this.state = state;
    }

    long habitId() {
        return habitId;
    }

    LocalDate occurrenceDate() {
        return occurrenceDate;
    }
    LocalDate effectiveDate() {
        return effectiveDate;
    }

    boolean scheduleException() {
        return scheduleException;
    }

    LocalTime scheduledTime() {
        return scheduledTime;
    }

    Integer durationMinutes() {
        return durationMinutes;
    }

    String observation() {
        return observation;
    }

    void updateObservation(String value) {
        observation = value == null || value.isBlank() ? null : value.strip();
    }

    boolean deleted() {
        return deleted;
    }

    void markDeleted(boolean restoreOrigin) {
        deleted = true;
        if (restoreOrigin) {
            effectiveDate = occurrenceDate;
            scheduleException = false;
            scheduledTime = null;
            durationMinutes = null;
        }
    }

    void reschedule(LocalDate date, LocalTime time, Integer duration) {
        effectiveDate = date;
        scheduleException = true;
        scheduledTime = time;
        durationMinutes = duration;
    }
}
