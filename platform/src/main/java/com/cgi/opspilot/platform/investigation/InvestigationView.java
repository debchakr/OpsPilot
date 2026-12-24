package com.cgi.opspilot.platform.investigation;

import java.time.Instant;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public record InvestigationView(
    UUID id,
    UUID incidentId,
    String status,
    String probableCause,
    String confidence,
    JsonNode analysis,
    String model,
    int knowledgeHits,
    String error,
    Instant createdAt) {}
