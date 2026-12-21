package br.com.kairos.exercise;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface ExerciseEntryRepository extends JpaRepository<ExerciseEntry, Long> {
    List<ExerciseEntry> findAllByOwnerIdOrderByExerciseDateDescIdDesc(long ownerId);

    List<ExerciseEntry> findAllByOwnerIdAndExerciseDateOrderByIdDesc(long ownerId, LocalDate exerciseDate);

    List<ExerciseEntry> findAllByOwnerIdAndExerciseDateBetweenOrderByExerciseDateDescIdDesc(
            long ownerId, LocalDate from, LocalDate to);

    Optional<ExerciseEntry> findByIdAndOwnerId(long id, long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ExerciseEntry> findForUpdateByIdAndOwnerId(long id, long ownerId);
}
