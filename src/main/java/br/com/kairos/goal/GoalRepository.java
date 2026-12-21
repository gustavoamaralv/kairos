package br.com.kairos.goal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findAllByOwnerIdOrderByIdAsc(long ownerId);

    List<Goal> findAllByIdIn(Collection<Long> ids);

    Optional<Goal> findByIdAndOwnerId(long id, long ownerId);
}
