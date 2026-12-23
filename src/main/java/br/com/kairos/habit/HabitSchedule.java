package br.com.kairos.habit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalTime;

/** Um trecho da linha do tempo de recorrência de um hábito. Vale de {@code effectiveFrom} até o próximo trecho. */
@Entity
@Table(name = "habit_schedule")
class HabitSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long habitId;

    @Column(nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    @Column(nullable = false)
    private int weekdaysMask;

    @Column(nullable = false)
    private boolean active;
    private LocalTime scheduledTime;
    private Integer durationMinutes;

    protected HabitSchedule() {
    }

    HabitSchedule(long habitId, LocalDate effectiveFrom, int weekdaysMask, boolean active) {
        this.habitId = habitId;
        this.effectiveFrom = effectiveFrom;
        this.weekdaysMask = weekdaysMask;
        this.active = active;
    }

    long habitId() {
        return habitId;
    }

    LocalDate effectiveFrom() {
        return effectiveFrom;
    }

    int weekdaysMask() {
        return weekdaysMask;
    }

    boolean active() {
        return active;
    }

    LocalTime scheduledTime() {
        return scheduledTime;
    }

    Integer durationMinutes() {
        return durationMinutes;
    }

    HabitSchedule timing(LocalTime time, Integer duration) {
        scheduledTime = time;
        durationMinutes = duration;
        return this;
    }

    void change(int weekdaysMask, boolean active) {
        this.weekdaysMask = weekdaysMask;
        this.active = active;
    }
}
