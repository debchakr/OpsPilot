package com.cgi.opspilot.platform.investigation;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record InvestigationView(UUID id, UUID incidentId, String status, String probableCause, String confidence,
                                JsonNode analysis, String model, int knowledgeHits, String error,
                                Instant createdAt) {
}