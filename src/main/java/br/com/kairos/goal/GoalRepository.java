package br.com.kairos.goal;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface GoalRepository extends JpaRepository<Goal, Long> {
    List<Goal> findAllByOwnerIdOrderByIdAsc(long ownerId);

    List<Goal> findAllByIdIn(Collection<Long> ids);

    Optional<Goal> findByIdAndOwnerId(long id, long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Goal> findForUpdateByIdAndOwnerId(long id, long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Goal> findAllForUpdateByOwnerIdAndIdInOrderByIdAsc(long ownerId, Collection<Long> ids);
}
