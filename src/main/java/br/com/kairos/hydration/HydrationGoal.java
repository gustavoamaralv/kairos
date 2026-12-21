package br.com.kairos.hydration;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "hydration_goal")
class HydrationGoal {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, updatable = false)
    private LocalDate effectiveFrom;

    @Column(nullable = false)
    private int targetMl;

    protected HydrationGoal() {
    }

    HydrationGoal(long ownerId, LocalDate effectiveFrom, int targetMl) {
        this.ownerId = ownerId;
        this.effectiveFrom = effectiveFrom;
        this.targetMl = targetMl;
    }

    LocalDate effectiveFrom() {
        return effectiveFrom;
    }

    int targetMl() {
        return targetMl;
    }

    void targetMl(int targetMl) {
        this.targetMl = targetMl;
    }
}
