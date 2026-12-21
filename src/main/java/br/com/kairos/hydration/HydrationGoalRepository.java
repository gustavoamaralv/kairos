package br.com.kairos.hydration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface HydrationGoalRepository extends JpaRepository<HydrationGoal, Long> {
    List<HydrationGoal> findAllByOwnerIdOrderByEffectiveFromAsc(long ownerId);
}
