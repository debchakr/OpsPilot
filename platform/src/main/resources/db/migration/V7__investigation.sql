CREATE TABLE investigations (
                                id             UUID         NOT NULL,
                                incident_id    UUID         NOT NULL,
                                status         VARCHAR(20)  NOT NULL,
                                probable_cause TEXT,
                                confidence     VARCHAR(10),
                                analysis       TEXT         NOT NULL DEFAULT '{}',
                                model          VARCHAR(100),
                                knowledge_hits INTEGER      NOT NULL DEFAULT 0,
                                error          VARCHAR(1000),
                                created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
                                CONSTRAINT pk_investigations PRIMARY KEY (id),
                                CONSTRAINT fk_investigation_incident FOREIGN KEY (incident_id)
                                    REFERENCES incidents (id) ON DELETE CASCADE
);
CREATE INDEX idx_investigations_incident ON investigations (incident_id, created_at DESC);