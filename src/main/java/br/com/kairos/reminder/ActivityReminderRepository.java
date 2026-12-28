package br.com.kairos.reminder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface ActivityReminderRepository extends JpaRepository<ActivityReminder, Long> {
    List<ActivityReminder> findAllByOwnerIdOrderByIdDesc(long ownerId);

    List<ActivityReminder> findAllByOwnerIdAndEnabledTrue(long ownerId);

    Optional<ActivityReminder> findByOwnerIdAndKindAndTargetId(long ownerId, String kind, long targetId);

    Optional<ActivityReminder> findByIdAndOwnerId(long id, long ownerId);
}
