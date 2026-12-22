package com.cgi.opspilot.platform.intake;

import java.time.Instant;
import java.util.UUID;

/** One incident: a problem raised by an alert (Spring Boot Admin or Splunk) for an application. */
public record Incident(
    UUID id,
    UUID applicationId,
    UUID environmentId,
    String source,
    String type,
    String status,
    String summary,
    Instant openedAt,
    Instant lastEventAt,
    Instant closedAt,
    Instant recoveredAt,
    int eventCount) {}
