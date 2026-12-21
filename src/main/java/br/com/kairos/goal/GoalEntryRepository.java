package br.com.kairos.goal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface GoalEntryRepository extends JpaRepository<GoalEntry, Long> {
    boolean existsByGoalId(long goalId);

    Optional<GoalEntry> findFirstByGoalIdOrderByEntryDateAsc(long goalId);

    Optional<GoalEntry> findByIdAndGoalId(long id, long goalId);

    List<GoalEntry> findAllByGoalIdAndEntryDateBetweenOrderByEntryDateDescIdDesc(
            long goalId, LocalDate from, LocalDate to);

    List<GoalEntry> findAllByGoalIdInAndEntryDateBetween(
            Collection<Long> goalIds, LocalDate from, LocalDate to);

    List<GoalEntry> findAllByExerciseId(long exerciseId);

    List<GoalEntry> findAllByExerciseIdIn(Collection<Long> exerciseIds);

    void deleteAllByExerciseId(long exerciseId);
}
