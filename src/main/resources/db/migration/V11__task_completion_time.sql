ALTER TABLE task ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE task ADD CONSTRAINT ck_task_completion_state
    CHECK (completed_at IS NULL OR state = 'DONE');
