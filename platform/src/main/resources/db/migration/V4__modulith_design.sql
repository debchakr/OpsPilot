-- Step 6: tables for the Modulith design (registry settings, anomaly state, evidence, event registry).

ALTER TABLE applications
    ADD COLUMN criticality           VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    ADD COLUMN monitoring            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN notification_targets  VARCHAR(1000);

ALTER TABLE environments
    ADD COLUMN spring_boot_admin_name VARCHAR(100),
    ADD COLUMN metric_name            VARCHAR(100) NOT NULL DEFAULT 'logback.events',
    ADD COLUMN metric_tag             VARCHAR(100) NOT NULL DEFAULT 'level:error',
    ADD COLUMN error_threshold        INTEGER      NOT NULL DEFAULT 20,
    ADD COLUMN window_seconds         INTEGER      NOT NULL DEFAULT 300;

-- Anomaly Detection: last reading and current state per environment.
CREATE TABLE anomaly_state (
    environment_id UUID        NOT NULL,
    status         VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    last_value     DOUBLE PRECISION,
    last_at        TIMESTAMPTZ,
    last_delta     DOUBLE PRECISION,
    CONSTRAINT pk_anomaly_state PRIMARY KEY (environment_id),
    CONSTRAINT fk_anomaly_env FOREIGN KEY (environment_id) REFERENCES environments (id) ON DELETE CASCADE
);

-- Evidence Collection: masked summaries only, never raw logs.
CREATE TABLE evidence_records (
    id           UUID         NOT NULL,
    incident_id  UUID         NOT NULL,
    source       VARCHAR(30)  NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    group_count  INTEGER      NOT NULL DEFAULT 0,
    summary      TEXT         NOT NULL,
    window_from  TIMESTAMPTZ,
    window_to    TIMESTAMPTZ,
    collected_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_evidence_records PRIMARY KEY (id),
    CONSTRAINT fk_evidence_incident FOREIGN KEY (incident_id) REFERENCES incidents (id) ON DELETE CASCADE
);
CREATE INDEX idx_evidence_incident ON evidence_records (incident_id);
CREATE INDEX idx_evidence_collected ON evidence_records (collected_at);

-- Spring Modulith event publication registry (JDBC variant, schema as shipped with Modulith 1.2).
CREATE TABLE IF NOT EXISTS event_publication (
    id               UUID                     NOT NULL,
    listener_id      TEXT                     NOT NULL,
    event_type       TEXT                     NOT NULL,
    serialized_event TEXT                     NOT NULL,
    publication_date TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date  TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS event_publication_serialized_event_hash_idx
    ON event_publication USING hash (serialized_event);
CREATE INDEX IF NOT EXISTS event_publication_by_completion_date_idx
    ON event_publication (completion_date);
