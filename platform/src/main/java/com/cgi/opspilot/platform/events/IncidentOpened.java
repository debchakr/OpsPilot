package com.cgi.opspilot.platform.events;

import java.time.Instant;
import java.util.UUID;

/** Intake -> Evidence Collection: a new incident exists, go and read the evidence for this window. */
public record IncidentOpened(UUID incidentId, UUID applicationId, String type,
                             Instant windowFrom, Instant windowTo) {
}
