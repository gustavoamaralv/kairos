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

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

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

    @Column(length = 40)
    private String category;

    @Column(length = 500)
    private String observation;

    private LocalDate scheduledDate;
    private LocalTime scheduledTime;
    private Integer durationMinutes;

    @Column(nullable = false)
    private boolean completed;

    private Instant completedAt;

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
        category = input.category() == null || input.category().isBlank() ? null : input.category().strip();
        scheduledDate = input.scheduledDate();
        scheduledTime = input.scheduledTime();
        durationMinutes = input.durationMinutes();
    }

    void updateObservation(String value) {
        observation = value == null || value.isBlank() ? null : value.strip();
    }

    ActivityState state() {
        return state;
    }

    void changeState(ActivityState state, Instant changedAt) {
        if (this.state == state) {
            return;
        }
        this.state = state;
        completed = state == ActivityState.DONE;
        completedAt = completed ? changedAt : null;
    }

    LocalDate scheduledDate() {
        return scheduledDate;
    }

    TaskView view(ZoneId zone) {
        return new TaskView(id, title, notes, category, observation, scheduledDate, scheduledTime, durationMinutes,
                completed, state, completedAt, punctuality(zone));
    }

    private TaskView.Punctuality punctuality(ZoneId zone) {
        if (completedAt == null || scheduledDate == null || scheduledTime == null || durationMinutes == null) {
            return null;
        }
        var start = scheduledDate.atTime(scheduledTime).atZone(zone);
        if (completedAt.isBefore(start.toInstant())) {
            return TaskView.Punctuality.EARLY;
        }
        if (completedAt.isAfter(start.plusMinutes(durationMinutes).toInstant())) {
            return TaskView.Punctuality.LATE;
        }
        return TaskView.Punctuality.ON_TIME;
    }
}
