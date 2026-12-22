ALTER TABLE event_publication
    ADD COLUMN status                 TEXT,
    ADD COLUMN completion_attempts    INTEGER,
    ADD COLUMN last_resubmission_date TIMESTAMPTZ;

UPDATE event_publication
SET status = CASE WHEN completion_date IS NULL THEN 'PUBLISHED' ELSE 'COMPLETED' END,
    completion_attempts = 0;
