package com.cgi.opspilot.platform.knowledge;

import java.util.UUID;

public record KnowledgeHit(UUID documentId, String title, String type, String sourceUrl, String content,
                           double score) {
}