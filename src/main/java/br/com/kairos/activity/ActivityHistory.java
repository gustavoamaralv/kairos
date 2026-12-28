package br.com.kairos.activity;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

@Component
public class ActivityHistory {
    private final JdbcClient jdbc;
    private final Clock clock;

    ActivityHistory(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record Entry(Instant changedAt, ActivityState previousState, ActivityState newState,
                        MissedReason reason, String details) {
    }

    // Callers resolve and, for writes, lock the owning activity inside their transaction.
    public enum Subject {
        TASK("task_id"), OCCURRENCE("occurrence_id");

        private final String column;

        Subject(String column) {
            this.column = column;
        }
    }

    public List<Entry> list(Subject subject, long id) {
        return entries(subject, id, "").list();
    }

    public void record(Subject subject, long id, ActivityState previous, StateChange change) {
        record(subject, id, previous, change, clock.instant());
    }

    public void record(Subject subject, long id, ActivityState previous, StateChange change, Instant changedAt) {
        if (previous == change.state()) {
            if (previous != ActivityState.MISSED) {
                return;
            }
            var latest = entries(subject, id, " FETCH FIRST 1 ROW ONLY").optional().orElse(null);
            if (latest != null && change.reason() == latest.reason() && Objects.equals(change.details(), latest.details())) {
                return;
            }
        }
        jdbc.sql("INSERT INTO activity_state_change (" + subject.column + """
                , changed_at, previous_state, new_state, reason, details)
                VALUES (:id, :at, :previous, :state, :reason, :details)
                """)
                .param("id", id)
                .param("at", OffsetDateTime.ofInstant(changedAt, ZoneOffset.UTC))
                .param("previous", previous.name())
                .param("state", change.state().name())
                .param("reason", change.reason() == null ? null : change.reason().name())
                .param("details", change.details())
                .update();
    }

    private JdbcClient.MappedQuerySpec<Entry> entries(Subject subject, long id, String limit) {
        return jdbc.sql("""
                SELECT changed_at, previous_state, new_state, reason, details
                FROM activity_state_change WHERE
                """ + subject.column + " = :id ORDER BY id DESC" + limit)
                .param("id", id)
                .query((row, number) -> {
                    String previous = row.getString("previous_state");
                    String reason = row.getString("reason");
                    return new Entry(row.getObject("changed_at", OffsetDateTime.class).toInstant(),
                            previous == null ? null : ActivityState.valueOf(previous),
                            ActivityState.valueOf(row.getString("new_state")),
                            reason == null ? null : MissedReason.valueOf(reason), row.getString("details"));
                });
    }
}
