package br.com.kairos.habit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface HabitRepository extends JpaRepository<Habit, Long> {
    List<Habit> findAllByOwnerIdOrderByIdAsc(long ownerId);

    List<Habit> findAllByOwnerIdAndStartDateLessThanEqualOrderByIdAsc(long ownerId, LocalDate date);

    Optional<Habit> findByIdAndOwnerId(long id, long ownerId);
}