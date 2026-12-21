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

import java.time.LocalDate;

@Entity
@Table(name = "goal")
class Goal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(length = 40)
    private String category;

    @Column(nullable = false, length = 30)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GoalFrequency frequency;

    @Column(nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private GoalStatus status;

    private LocalDate archivedAt;

    @Version
    private long version;

    protected Goal() {
    }

    Goal(long ownerId, GoalInput input) {
        this.ownerId = ownerId;
        this.status = GoalStatus.ACTIVE;
        this.frequency = input.frequency();
        this.startDate = input.startDate();
        this.unit = input.unit().strip();
        updateDetails(input);
    }

    void updateDetails(GoalInput input) {
        this.name = input.name().strip();
        this.description = blankToNull(input.description());
        this.category = blankToNull(input.category());
        this.unit = input.unit().strip();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    long id() {
        return id;
    }

    long ownerId() {
        return ownerId;
    }

    String name() {
        return name;
    }

    String description() {
        return description;
    }

    String category() {
        return category;
    }

    String unit() {
        return unit;
    }

    GoalFrequency frequency() {
        return frequency;
    }

    void frequency(GoalFrequency frequency) {
        this.frequency = frequency;
    }

    LocalDate startDate() {
        return startDate;
    }

    void startDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    GoalStatus status() {
        return status;
    }

    LocalDate archivedAt() {
        return archivedAt;
    }

    void archive(LocalDate today) {
        this.status = GoalStatus.ARCHIVED;
        this.archivedAt = today;
    }
}
