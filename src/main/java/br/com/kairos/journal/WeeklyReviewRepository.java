package br.com.kairos.journal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

interface WeeklyReviewRepository extends JpaRepository<WeeklyReview, Long> {
    Optional<WeeklyReview> findByOwnerIdAndWeekStart(long ownerId, LocalDate weekStart);

    List<WeeklyReview> findTop12ByOwnerIdOrderByWeekStartDesc(long ownerId);
}
