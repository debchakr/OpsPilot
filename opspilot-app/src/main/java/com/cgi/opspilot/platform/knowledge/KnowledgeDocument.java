package com.cgi.opspilot.platform.knowledge;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeDocument(UUID id, UUID applicationId, String type, String title, String sourceUrl,
                                Instant createdAt, int chunks) {
}