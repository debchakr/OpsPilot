-- Knowledge and Vector: runbooks, post-mortems and notes, split into chunks with an embedding each.
-- vector(768) matches the nomic-embed-text model.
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