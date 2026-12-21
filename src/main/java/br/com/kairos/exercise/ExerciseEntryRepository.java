package br.com.kairos.exercise;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface ExerciseEntryRepository extends JpaRepository<ExerciseEntry, Long> {
    List<ExerciseEntry> findAllByOwnerIdOrderByExerciseDateDescIdDesc(long ownerId);

    List<ExerciseEntry> findAllByOwnerIdAndExerciseDateOrderByIdDesc(long ownerId, LocalDate exerciseDate);

    List<ExerciseEntry> findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(
            long ownerId, LocalDate from, LocalDate to);

    Optional<ExerciseEntry> findByIdAndOwnerId(long id, long ownerId);
}
