CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE applications (
    id          UUID         NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    owner_team  VARCHAR(100),
    runbook_url VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_applications PRIMARY KEY (id),
    CONSTRAINT uq_applications_name UNIQUE (name)
);

CREATE TABLE environments (
    id                UUID         NOT NULL,
    application_id    UUID         NOT NULL,
    name              VARCHAR(50)  NOT NULL,
    base_url          VARCHAR(500) NOT NULL,
    health_path       VARCHAR(200) NOT NULL DEFAULT '/actuator/health',
    metrics_path      VARCHAR(200) NOT NULL DEFAULT '/actuator/prometheus',
    deployment_source VARCHAR(30)  NOT NULL DEFAULT 'NONE',
    secret_ref        VARCHAR(200),
    enabled           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_environments PRIMARY KEY (id),
    CONSTRAINT fk_environments_application FOREIGN KEY (application_id)
        REFERENCES applications (id) ON DELETE CASCADE,
    CONSTRAINT uq_environments_app_name UNIQUE (application_id, name)
);

CREATE INDEX idx_environments_application ON environments (application_id);
