ALTER TABLE goal_entry ADD CONSTRAINT goal_entry_source_exercise_ck
    CHECK ((source = 'MANUAL' AND exercise_id IS NULL)
        OR (source = 'EXERCISE' AND exercise_id IS NOT NULL));

-- The UNIQUE constraints already index these columns in the same order.
DROP INDEX goal_target_goal_date_idx;
DROP INDEX hydration_goal_owner_date_idx;
