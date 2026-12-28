package br.com.kairos.journal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface DailyCheckinRepository extends JpaRepository<DailyCheckin, Long> {
    Optional<DailyCheckin> findByOwnerIdAndEntryDate(long ownerId, LocalDate entryDate);

    List<DailyCheckin> findAllByOwnerIdAndEntryDateBetweenOrderByEntryDateDesc(
            long ownerId, LocalDate from, LocalDate to);
}
