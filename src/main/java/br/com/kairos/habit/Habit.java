package br.com.kairos.habit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Entity
@Table(name = "habit")
class Habit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private long ownerId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(length = 40)
    private String category;

    private LocalTime scheduledTime;
    private Integer durationMinutes;

    @Column(nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private HabitStatus status;

    @Version
    private long version;

    protected Habit() {
    }

    Habit(long ownerId, HabitInput input) {
        this.ownerId = ownerId;
        this.status = HabitStatus.ACTIVE;
        this.startDate = input.startDate();
        update(input);
    }

    /** Atualiza os dados descritivos. Data de início e recorrência têm regras próprias no serviço. */
    void update(HabitInput input) {
        updateMetadata(input.name(), input.description(), input.category());
        scheduledTime = input.scheduledTime();
        durationMinutes = input.durationMinutes();
    }

    void updateMetadata(String newName, String newDescription, String newCategory) {
        name = newName.strip();
        description = blankToNull(newDescription);
        category = blankToNull(newCategory);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    long id() {
        return id;
    }

    LocalDate startDate() {
        return startDate;
    }

    void startDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    HabitStatus status() {
        return status;
    }

    void status(HabitStatus status) {
        this.status = status;
    }

    String name() {
        return name;
    }

    String description() {
        return description;
    }

    String category() {
        return category;
    }

    LocalTime scheduledTime() {
        return scheduledTime;
    }

    Integer durationMinutes() {
        return durationMinutes;
    }

    HabitView view(HabitSchedule schedule) {
        int weekdaysMask = schedule.weekdaysMask();
        boolean daily = weekdaysMask == Weekdays.ALL;
        return new HabitView(id, name, description, category, schedule.scheduledTime(), schedule.durationMinutes(), startDate, status,
                daily ? Frequency.DAILY : Frequency.WEEKLY, daily ? List.of() : Weekdays.days(weekdaysMask));
    }
}