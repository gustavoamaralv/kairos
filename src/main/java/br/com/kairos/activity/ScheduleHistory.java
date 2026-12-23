package br.com.kairos.activity;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Component
public class ScheduleHistory {
    public enum Subject {
        TASK("task_id"), OCCURRENCE("occurrence_id"), HABIT("habit_id");

        private final String column;

        Subject(String column) {
            this.column = column;
        }
    }

    public enum Scope { INDIVIDUAL, THIS_AND_FOLLOWING, ALL, SERIES_SETTINGS }

    public record Programming(LocalDate date, LocalTime time, Integer duration, Integer weekdays) {}
    public record Entry(Instant changedAt, Scope scope, Programming previous, Programming next, String observation) {}

    private final JdbcClient jdbc;
    private final Clock clock;

    ScheduleHistory(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    // Callers resolve ownership and hold the task or habit lock inside their transaction.
    public void record(Subject subject, long id, Scope scope, Programming previous, Programming next,
                       String observation) {
        if (previous.equals(next)) return;
        jdbc.sql("INSERT INTO activity_schedule_change (" + subject.column + """
                , scope, changed_at, previous_date, previous_time, previous_duration, previous_weekdays,
                  next_date, next_time, next_duration, next_weekdays, observation)
                VALUES (:id, :scope, :at, :previousDate, :previousTime, :previousDuration, :previousWeekdays,
                        :nextDate, :nextTime, :nextDuration, :nextWeekdays, :observation)
                """)
                .param("id", id).param("scope", scope.name())
                .param("at", OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .param("previousDate", previous.date()).param("previousTime", previous.time())
                .param("previousDuration", previous.duration()).param("previousWeekdays", previous.weekdays())
                .param("nextDate", next.date()).param("nextTime", next.time())
                .param("nextDuration", next.duration()).param("nextWeekdays", next.weekdays())
                .param("observation", observation == null || observation.isBlank() ? null : observation.strip())
                .update();
    }

    public List<Entry> list(Subject subject, long id) {
        return jdbc.sql("SELECT * FROM activity_schedule_change WHERE " + subject.column + " = :id ORDER BY id DESC")
                .param("id", id)
                .query((row, index) -> new Entry(row.getObject("changed_at", OffsetDateTime.class).toInstant(),
                        Scope.valueOf(row.getString("scope")), programming(row, "previous"), programming(row, "next"),
                        row.getString("observation")))
                .list();
    }

    private static Programming programming(ResultSet row, String prefix) throws SQLException {
        return new Programming(row.getObject(prefix + "_date", LocalDate.class),
                row.getObject(prefix + "_time", LocalTime.class),
                row.getObject(prefix + "_duration", Integer.class), row.getObject(prefix + "_weekdays", Integer.class));
    }
}
