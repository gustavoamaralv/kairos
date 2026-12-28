package br.com.kairos.exercise;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface WorkoutPlanRepository extends JpaRepository<WorkoutPlan, Long> {
    List<WorkoutPlan> findAllByOwnerIdAndActiveTrueOrderByIdDesc(long ownerId);

    Optional<WorkoutPlan> findByIdAndOwnerIdAndActiveTrue(long id, long ownerId);
}
