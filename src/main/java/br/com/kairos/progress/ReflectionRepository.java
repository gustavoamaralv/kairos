package br.com.kairos.progress;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ReflectionRepository extends JpaRepository<ActivityReflection, Long> {
    List<ActivityReflection> findAllByOwnerIdAndKindAndSubjectIdOrderByPeriodStartDesc(
            long ownerId, ReflectionKind kind, long subjectId);

    Optional<ActivityReflection> findByOwnerIdAndKindAndSubjectIdAndPeriodStart(
            long ownerId, ReflectionKind kind, long subjectId, LocalDate periodStart);

    boolean existsByOwnerIdAndKindAndSubjectId(long ownerId, ReflectionKind kind, long subjectId);

    boolean existsByOwnerIdAndKindAndSubjectIdAndPeriodStartLessThan(
            long ownerId, ReflectionKind kind, long subjectId, LocalDate periodStart);
}
