package br.com.kairos.goal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Entity
@Table(name = "goal_target")
class GoalTarget {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long goalId;

    @Column(nullable = false)
    private LocalDate effectiveFrom;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal targetAmount;

    protected GoalTarget() {
    }

    GoalTarget(long goalId, LocalDate effectiveFrom, BigDecimal targetAmount) {
        this.goalId = goalId;
        this.effectiveFrom = effectiveFrom;
        this.targetAmount = targetAmount.setScale(4, RoundingMode.HALF_UP);
    }

    long goalId() {
        return goalId;
    }

    LocalDate effectiveFrom() {
        return effectiveFrom;
    }

    void effectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    BigDecimal targetAmount() {
        return targetAmount;
    }

    void targetAmount(BigDecimal targetAmount) {
        this.targetAmount = targetAmount.setScale(4, RoundingMode.HALF_UP);
    }
}
