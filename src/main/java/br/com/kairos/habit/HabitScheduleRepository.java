package br.com.kairos.habit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

interface HabitScheduleRepository extends JpaRepository<HabitSchedule, Long> {
    List<HabitSchedule> findAllByHabitId(long habitId);

    List<HabitSchedule> findAllByHabitIdIn(Collection<Long> habitIds);
}