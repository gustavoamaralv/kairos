package br.com.kairos.reminder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "activity_reminder")
class ActivityReminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, updatable = false, length = 10)
    private String kind;

    @Column(nullable = false, updatable = false)
    private long targetId;

    @Column(nullable = false)
    private int minutesBefore;

    @Column(nullable = false)
    private boolean enabled = true;

    @Version
    private long version;

    protected ActivityReminder() {
    }

    ActivityReminder(long ownerId, String kind, long targetId, int minutesBefore, boolean enabled) {
        this.ownerId = ownerId;
        this.kind = kind;
        this.targetId = targetId;
        this.minutesBefore = minutesBefore;
        this.enabled = enabled;
    }

    Long id() { return id; }
    String kind() { return kind; }
    long targetId() { return targetId; }
    int minutesBefore() { return minutesBefore; }
    boolean enabled() { return enabled; }

    void update(int minutesBefore, boolean enabled) {
        this.minutesBefore = minutesBefore;
        this.enabled = enabled;
    }
}
