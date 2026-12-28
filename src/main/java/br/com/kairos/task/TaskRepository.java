package br.com.kairos.task;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findAllByOwnerIdOrderByIdDesc(long ownerId);

    @Query("""
            select t from Task t where t.ownerId = :ownerId
              and (t.scheduledDate between :from and :to or t.completedAt between :start and :through)
            """)
    List<Task> findForProgress(long ownerId, LocalDate from, LocalDate to, Instant start, Instant through);

    @Query("""
            select t from Task t where t.ownerId = :ownerId
              and t.scheduledDate is null and t.state = br.com.kairos.activity.ActivityState.MISSED
            """)
    List<Task> findUnscheduledMissed(long ownerId);

    Optional<Task> findByIdAndOwnerId(long id, long ownerId);

    boolean existsByOwnerIdAndRecurrenceSeriesIdAndScheduledDate(long ownerId, long recurrenceSeriesId, LocalDate scheduledDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Task> findLockedByIdAndOwnerId(long id, long ownerId);
}
