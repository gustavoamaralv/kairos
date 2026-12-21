package br.com.kairos.goal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

interface GoalTargetRepository extends JpaRepository<GoalTarget, Long> {
    List<GoalTarget> findAllByGoalIdOrderByEffectiveFromAsc(long goalId);

    List<GoalTarget> findAllByGoalIdIn(Collection<Long> goalIds);
}
