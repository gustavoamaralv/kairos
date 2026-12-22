package br.com.kairos.task;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findAllByOwnerIdOrderByIdDesc(long ownerId);

    Optional<Task> findByIdAndOwnerId(long id, long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Task> findLockedByIdAndOwnerId(long id, long ownerId);
}
