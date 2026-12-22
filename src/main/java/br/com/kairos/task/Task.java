package br.com.kairos.task;

import br.com.kairos.activity.ActivityState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "task")
class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 1000)
    private String notes;

    private LocalDate scheduledDate;
    private LocalTime scheduledTime;
    private Integer durationMinutes;

    @Column(nullable = false)
    private boolean completed;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ActivityState state = ActivityState.PENDING;

    @Version
    private long version;

    protected Task() {
    }

    Task(long ownerId, TaskInput input) {
        this.ownerId = ownerId;
        update(input);
    }

    void update(TaskInput input) {
        title = input.title().strip();
        notes = input.notes() == null || input.notes().isBlank() ? null : input.notes().strip();
        scheduledDate = input.scheduledDate();
        scheduledTime = input.scheduledTime();
        durationMinutes = input.durationMinutes();
    }

    ActivityState state() {
        return state;
    }

    void changeState(ActivityState state) {
        this.state = state;
        completed = state == ActivityState.DONE;
    }

    TaskView view() {
        return new TaskView(id, title, notes, scheduledDate, scheduledTime, durationMinutes, completed, state);
    }
}
