package br.com.kairos.progress;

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
@Table(name = "activity_reflection")
class ActivityReflection {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private ReflectionKind kind;

    @Column(nullable = false, updatable = false)
    private long subjectId;

    @Column(nullable = false, updatable = false)
    private LocalDate periodStart;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ReflectionReason reason;

    @Column(length = 500)
    private String details;

    @Version
    private long version;

    protected ActivityReflection() {
    }

    ActivityReflection(long ownerId, ReflectionKind kind, long subjectId, LocalDate periodStart) {
        this.ownerId = ownerId;
        this.kind = kind;
        this.subjectId = subjectId;
        this.periodStart = periodStart;
    }

    void change(ReflectionReason reason, String details) {
        this.reason = reason;
        this.details = details == null || details.isBlank() ? null : details.strip();
    }

    View view() {
        return new View(periodStart, reason, details);
    }

    record View(LocalDate periodStart, ReflectionReason reason, String details) {
    }
}
