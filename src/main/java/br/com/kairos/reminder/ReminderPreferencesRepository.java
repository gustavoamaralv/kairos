package br.com.kairos.reminder;

import org.springframework.data.jpa.repository.JpaRepository;

interface ReminderPreferencesRepository extends JpaRepository<ReminderPreferences, Long> {
}
