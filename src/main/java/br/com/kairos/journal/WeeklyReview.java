package br.com.kairos.journal;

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
@Table(name = "weekly_review")
class WeeklyReview {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, updatable = false)
    private LocalDate weekStart;

    @Column(length = 1000)
    private String wins;

    @Column(length = 1000)
    private String obstacles;

    @Column(length = 1000)
    private String goalAdjustments;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected WeeklyReview() {
    }

    WeeklyReview(long ownerId, LocalDate weekStart, Instant now) {
        this.ownerId = ownerId;
        this.weekStart = weekStart;
        this.updatedAt = now;
    }

    void update(String wins, String obstacles, String goalAdjustments, Instant now) {
        this.wins = clean(wins);
        this.obstacles = clean(obstacles);
        this.goalAdjustments = clean(goalAdjustments);
        this.updatedAt = now;
    }

    boolean isEmpty() {
        return wins == null && obstacles == null && goalAdjustments == null;
    }

    WeeklyReviewView view() {
        return new WeeklyReviewView(weekStart, weekStart.plusDays(6), wins, obstacles, goalAdjustments, updatedAt);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
