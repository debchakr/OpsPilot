ALTER TABLE environments ADD COLUMN log_search VARCHAR(1000);

CREATE TABLE health_checks (
    id               BIGSERIAL    NOT NULL,
    environment_id   UUID         NOT NULL,
    checked_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    status           VARCHAR(20)  NOT NULL,
    response_time_ms BIGINT,
    error            VARCHAR(1000),
    CONSTRAINT pk_health_checks PRIMARY KEY (id),
    CONSTRAINT fk_health_environment FOREIGN KEY (environment_id)
        REFERENCES environments (id) ON DELETE CASCADE
);
CREATE INDEX idx_health_env_time ON health_checks (environment_id, checked_at DESC);

CREATE TABLE metric_samples (
    id             BIGSERIAL        NOT NULL,
    environment_id UUID             NOT NULL,
    collected_at   TIMESTAMPTZ      NOT NULL DEFAULT now(),
    metric_name    VARCHAR(100)     NOT NULL,
    metric_value   DOUBLE PRECISION NOT NULL,
    CONSTRAINT pk_metric_samples PRIMARY KEY (id),
    CONSTRAINT fk_metric_environment FOREIGN KEY (environment_id)
        REFERENCES environments (id) ON DELETE CASCADE
);
CREATE INDEX idx_metric_env_name_time ON metric_samples (environment_id, metric_name, collected_at DESC);

CREATE TABLE log_events (
    id             BIGSERIAL    NOT NULL,
    environment_id UUID         NOT NULL,
    event_time     TIMESTAMPTZ  NOT NULL,
    level          VARCHAR(10)  NOT NULL,
    message        TEXT         NOT NULL,
    source         VARCHAR(300),
    external_id    VARCHAR(200) NOT NULL,
    CONSTRAINT pk_log_events PRIMARY KEY (id),
    CONSTRAINT fk_log_environment FOREIGN KEY (environment_id)
        REFERENCES environments (id) ON DELETE CASCADE,
    CONSTRAINT uq_log_event UNIQUE (environment_id, external_id)
);
CREATE INDEX idx_log_env_time ON log_events (environment_id, event_time DESC);
