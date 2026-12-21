-- Spring Modulith 2.x reads three more columns of event_publication than the 1.2 schema created in V4
-- (status, completion_attempts, last_resubmission_date). Without them the application fails at start-up in
-- JdbcEventPublicationRepositoryV2.findIncompletePublications ("column status does not exist").
-- Schema initialisation is disabled in application.yml, so Flyway owns this table.

ALTER TABLE event_publication
    ADD COLUMN IF NOT EXISTS status                 TEXT,
    ADD COLUMN IF NOT EXISTS completion_attempts    INT,
    ADD COLUMN IF NOT EXISTS last_resubmission_date TIMESTAMP WITH TIME ZONE;

-- Rows written before this migration: derive the new fields from completion_date.
UPDATE event_publication
SET status              = CASE WHEN completion_date IS NULL THEN 'PUBLISHED' ELSE 'COMPLETED' END,
    completion_attempts = COALESCE(completion_attempts, 0)
WHERE status IS NULL;
