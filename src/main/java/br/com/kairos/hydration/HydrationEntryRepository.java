package br.com.kairos.hydration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface HydrationEntryRepository extends JpaRepository<HydrationEntry, Long> {
    List<HydrationEntry> findAllByOwnerIdAndEntryDateOrderByIdAsc(long ownerId, LocalDate entryDate);

    List<HydrationEntry> findAllByOwnerIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
            long ownerId, LocalDate from, LocalDate to);

    Optional<HydrationEntry> findByIdAndOwnerId(long id, long ownerId);
}
