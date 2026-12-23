CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE applications (
    id                     UUID         NOT NULL,
    name                   VARCHAR(100) NOT NULL,
    description            VARCHAR(500),
    owner_team             VARCHAR(100),
    git_url                VARCHAR(500),
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    criticality            VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    enabled                BOOLEAN      NOT NULL DEFAULT TRUE,
    error_threshold        INTEGER      NOT NULL DEFAULT 20,
    window_seconds         INTEGER      NOT NULL DEFAULT 300,
    CONSTRAINT pk_applications PRIMARY KEY (id),
    CONSTRAINT uq_applications_name UNIQUE (name)
);

CREATE TABLE incidents (
    id             UUID         NOT NULL,
    application_id UUID         NOT NULL,
    source         VARCHAR(30)  NOT NULL,
    type           VARCHAR(30)  NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    summary        VARCHAR(500) NOT NULL,
    opened_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_event_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at      TIMESTAMPTZ,
    recovered_at   TIMESTAMPTZ,
    event_count    INTEGER      NOT NULL DEFAULT 1,
    CONSTRAINT pk_incidents PRIMARY KEY (id),
    CONSTRAINT fk_incident_application FOREIGN KEY (application_id)
        REFERENCES applications (id) ON DELETE CASCADE
);
CREATE INDEX idx_incidents_status ON incidents (status, opened_at DESC);
CREATE INDEX idx_incidents_app_type ON incidents (application_id, type, status);

CREATE TABLE anomaly_state (
    application_id UUID             NOT NULL,
    status         VARCHAR(20)      NOT NULL DEFAULT 'NORMAL',
    last_value     DOUBLE PRECISION,
    last_at        TIMESTAMPTZ,
    last_delta     DOUBLE PRECISION,
    CONSTRAINT pk_anomaly_state PRIMARY KEY (application_id),
    CONSTRAINT fk_anomaly_application FOREIGN KEY (application_id)
        REFERENCES applications (id) ON DELETE CASCADE
);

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
    CONSTRAINT fk_evidence_incident FOREIGN KEY (incident_id)
        REFERENCES incidents (id) ON DELETE CASCADE
);
CREATE INDEX idx_evidence_incident ON evidence_records (incident_id);
CREATE INDEX idx_evidence_collected ON evidence_records (collected_at);

CREATE TABLE knowledge_documents (
    id             UUID         NOT NULL,
    application_id UUID,
    type           VARCHAR(20)  NOT NULL,
    title          VARCHAR(200) NOT NULL,
    source_url     VARCHAR(500),
    content        TEXT         NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_knowledge_documents PRIMARY KEY (id),
    CONSTRAINT fk_knowledge_application FOREIGN KEY (application_id)
        REFERENCES applications (id) ON DELETE CASCADE
);
CREATE INDEX idx_knowledge_documents_app ON knowledge_documents (application_id);

-- vector(768) matches the configured nomic-embed-text model.
CREATE TABLE knowledge_chunks (
    id          UUID        NOT NULL,
    document_id UUID        NOT NULL,
    chunk_index INTEGER     NOT NULL,
    content     TEXT        NOT NULL,
    embedding   vector(768) NOT NULL,
    CONSTRAINT pk_knowledge_chunks PRIMARY KEY (id),
    CONSTRAINT fk_chunk_document FOREIGN KEY (document_id)
        REFERENCES knowledge_documents (id) ON DELETE CASCADE
);
CREATE INDEX idx_knowledge_chunks_document ON knowledge_chunks (document_id);
CREATE INDEX idx_knowledge_chunks_embedding ON knowledge_chunks USING hnsw (embedding vector_cosine_ops);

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

-- Spring Modulith 2.x JDBC event publication registry.
CREATE TABLE event_publication (
    id                     UUID        NOT NULL,
    listener_id            TEXT        NOT NULL,
    event_type             TEXT        NOT NULL,
    serialized_event       TEXT        NOT NULL,
    publication_date       TIMESTAMPTZ NOT NULL,
    completion_date        TIMESTAMPTZ,
    status                 TEXT,
    completion_attempts    INTEGER,
    last_resubmission_date TIMESTAMPTZ,
    CONSTRAINT pk_event_publication PRIMARY KEY (id)
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);
