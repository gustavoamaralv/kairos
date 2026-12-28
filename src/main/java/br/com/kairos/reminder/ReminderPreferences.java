package br.com.kairos.reminder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "reminder_preferences")
class ReminderPreferences {
    @Id
    private Long ownerId;

    @Column(nullable = false)
    private boolean browserNotifications = true;

    @Column(nullable = false)
    private boolean soundEnabled = true;

    @Version
    private long version;

    protected ReminderPreferences() {
    }

    ReminderPreferences(long ownerId) {
        this.ownerId = ownerId;
    }

    boolean browserNotifications() { return browserNotifications; }
    boolean soundEnabled() { return soundEnabled; }

    void update(boolean browserNotifications, boolean soundEnabled) {
        this.browserNotifications = browserNotifications;
        this.soundEnabled = soundEnabled;
    }
}
