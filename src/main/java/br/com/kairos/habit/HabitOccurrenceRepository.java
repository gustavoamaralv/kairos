package br.com.kairos.habit;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface HabitOccurrenceRepository extends JpaRepository<HabitOccurrence, Long> {
    Optional<HabitOccurrence> findByHabitIdAndOccurrenceDate(long habitId, LocalDate date);

    boolean existsByHabitIdAndOccurrenceDateBefore(long habitId, LocalDate date);

    Optional<HabitOccurrence> findByHabitIdAndEffectiveDate(long habitId, LocalDate date);
    List<HabitOccurrence> findAllByHabitId(long habitId);
    List<HabitOccurrence> findAllByHabitIdAndScheduleExceptionTrue(long habitId);

    @Query("""
            select o from HabitOccurrence o
            where o.habitId in :habitIds
              and (o.occurrenceDate between :from and :to or o.effectiveDate between :from and :to)
            """)
    List<HabitOccurrence> findInRange(Collection<Long> habitIds, LocalDate from, LocalDate to);
}
