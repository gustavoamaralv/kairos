ALTER TABLE task ADD COLUMN recurrence_frequency VARCHAR(16) NOT NULL DEFAULT 'ONCE'
    CHECK (recurrence_frequency IN ('ONCE', 'DAILY', 'WEEKLY'));
ALTER TABLE task ADD COLUMN recurrence_weekdays VARCHAR(20);
ALTER TABLE task ADD COLUMN recurrence_series_id BIGINT;

CREATE INDEX task_recurrence_series_idx ON task (owner_id, recurrence_series_id, scheduled_date);
