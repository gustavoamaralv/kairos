package br.com.kairos.habit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

interface HabitOccurrenceRepository extends JpaRepository<HabitOccurrence, Long> {
    boolean existsByHabitIdAndOccurrenceDate(long habitId, LocalDate date);

    boolean existsByHabitIdAndOccurrenceDateBefore(long habitId, LocalDate date);

    List<HabitOccurrence> findAllByHabitIdInAndOccurrenceDateBetween(Collection<Long> habitIds, LocalDate from, LocalDate to);

    List<HabitOccurrence> findAllByHabitIdAndOccurrenceDateBetween(long habitId, LocalDate from, LocalDate to);

    void deleteByHabitIdAndOccurrenceDate(long habitId, LocalDate date);
}