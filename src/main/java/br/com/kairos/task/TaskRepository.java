package br.com.kairos.task;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findAllByOwnerIdOrderByIdDesc(long ownerId);

    Optional<Task> findByIdAndOwnerId(long id, long ownerId);
}
