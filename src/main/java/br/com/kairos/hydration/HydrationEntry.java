package br.com.kairos.hydration;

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
@Table(name = "hydration_entry")
class HydrationEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false)
    private int amountMl;

    @Column(nullable = false, updatable = false)
    private Instant recordedAt;

    @Version
    private long version;

    protected HydrationEntry() {
    }

    HydrationEntry(long ownerId, LocalDate entryDate, int amountMl, Instant recordedAt) {
        this.ownerId = ownerId;
        this.entryDate = entryDate;
        this.amountMl = amountMl;
        this.recordedAt = recordedAt;
    }

    void update(LocalDate entryDate, int amountMl) {
        this.entryDate = entryDate;
        this.amountMl = amountMl;
    }

    long id() {
        return id;
    }

    LocalDate entryDate() {
        return entryDate;
    }

    int amountMl() {
        return amountMl;
    }

    Instant recordedAt() {
        return recordedAt;
    }

    HydrationEntryView view() {
        return new HydrationEntryView(id, entryDate, amountMl, recordedAt);
    }
}
