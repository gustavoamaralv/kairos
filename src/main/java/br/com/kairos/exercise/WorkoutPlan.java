package br.com.kairos.exercise;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Entity
@Table(name = "workout_plan")
class WorkoutPlan {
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
    private int durationMinutes;

    private LocalTime scheduledTime;

    @Column(nullable = false, length = 16)
    private String frequency;

    @Column(length = 20)
    private String weekdays;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private boolean showInRoutine = true;

    private Long habitId;
    private Long taskId;

    @Column(length = 200)
    private String linkedGoalIds;

    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private boolean active = true;

    @Version
    private long version;

    protected WorkoutPlan() {
    }

    WorkoutPlan(long ownerId, String exerciseType, String category, int durationMinutes,
                LocalTime scheduledTime, String frequency, List<Integer> weekdays,
                LocalDate startDate, boolean showInRoutine, Long habitId, Long taskId,
                List<Long> linkedGoalIds, String notes) {
        this.ownerId = ownerId;
        this.exerciseType = exerciseType.strip();
        this.category = clean(category);
        this.durationMinutes = durationMinutes;
        this.scheduledTime = scheduledTime;
        this.frequency = frequency;
        this.weekdays = weekdays == null || weekdays.isEmpty() ? null
                : weekdays.stream().distinct().sorted().map(String::valueOf).collect(Collectors.joining(","));
        this.startDate = startDate;
        this.showInRoutine = showInRoutine;
        this.habitId = habitId;
        this.taskId = taskId;
        this.linkedGoalIds = linkedGoalIds == null || linkedGoalIds.isEmpty() ? null
                : linkedGoalIds.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        this.notes = clean(notes);
    }

    Long id() { return id; }
    String exerciseType() { return exerciseType; }
    String category() { return category; }
    int durationMinutes() { return durationMinutes; }
    LocalTime scheduledTime() { return scheduledTime; }
    String frequency() { return frequency; }
    LocalDate startDate() { return startDate; }
    boolean showInRoutine() { return showInRoutine; }
    Long habitId() { return habitId; }
    Long taskId() { return taskId; }
    String notes() { return notes; }
    boolean active() { return active; }

    void deactivate() {
        this.active = false;
    }

    void update(String exerciseType, String category, int durationMinutes, LocalTime scheduledTime,
                String frequency, List<Integer> weekdays, LocalDate startDate, boolean showInRoutine,
                List<Long> linkedGoalIds, String notes) {
        this.exerciseType = exerciseType.strip();
        this.category = clean(category);
        this.durationMinutes = durationMinutes;
        this.scheduledTime = scheduledTime;
        this.frequency = frequency;
        this.weekdays = weekdays == null || weekdays.isEmpty() ? null
                : weekdays.stream().distinct().sorted().map(String::valueOf).collect(Collectors.joining(","));
        this.startDate = startDate;
        this.showInRoutine = showInRoutine;
        this.linkedGoalIds = linkedGoalIds == null || linkedGoalIds.isEmpty() ? null
                : linkedGoalIds.stream().distinct().map(String::valueOf).collect(Collectors.joining(","));
        this.notes = clean(notes);
    }

    List<Integer> weekdayList() {
        if (weekdays == null || weekdays.isBlank()) return List.of();
        return Arrays.stream(weekdays.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(Integer::valueOf).toList();
    }

    List<Long> linkedGoalIdList() {
        if (linkedGoalIds == null || linkedGoalIds.isBlank()) return List.of();
        return Arrays.stream(linkedGoalIds.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(Long::valueOf).toList();
    }

    private static String clean(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }
}
