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
@Table(name = "daily_checkin")
class DailyCheckin {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, updatable = false)
    private LocalDate entryDate;

    private Integer mood;
    private Integer energy;

    @Column(length = 1000)
    private String note;

    @Column(length = 500)
    private String highlights;

    @Column(length = 500)
    private String adjustments;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected DailyCheckin() {
    }

    DailyCheckin(long ownerId, LocalDate entryDate, Instant now) {
        this.ownerId = ownerId;
        this.entryDate = entryDate;
        this.updatedAt = now;
    }

    void update(Integer mood, Integer energy, String note, String highlights, String adjustments, Instant now) {
        this.mood = mood;
        this.energy = energy;
        this.note = clean(note);
        this.highlights = clean(highlights);
        this.adjustments = clean(adjustments);
        this.updatedAt = now;
    }

    boolean isEmpty() {
        return mood == null && energy == null && note == null && highlights == null && adjustments == null;
    }

    DailyCheckinView view() {
        return new DailyCheckinView(entryDate, mood, energy, note, highlights, adjustments, updatedAt);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
