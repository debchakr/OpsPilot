CREATE TABLE incidents (
    id             UUID         NOT NULL,
    application_id UUID         NOT NULL,
    environment_id UUID,
    source         VARCHAR(30)  NOT NULL,
    type           VARCHAR(30)  NOT NULL,
    status         VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    summary        VARCHAR(500) NOT NULL,
    opened_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_event_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at      TIMESTAMPTZ,
    event_count    INT          NOT NULL DEFAULT 1,
    CONSTRAINT pk_incidents PRIMARY KEY (id),
    CONSTRAINT fk_incident_application FOREIGN KEY (application_id)
        REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT fk_incident_environment FOREIGN KEY (environment_id)
        REFERENCES environments (id) ON DELETE SET NULL
);

CREATE INDEX idx_incidents_status ON incidents (status, opened_at DESC);
CREATE INDEX idx_incidents_app_type ON incidents (application_id, type, status);
