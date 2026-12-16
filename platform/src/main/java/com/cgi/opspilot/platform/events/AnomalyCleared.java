package com.cgi.opspilot.platform.events;

import java.time.Instant;
import java.util.UUID;

/** Anomaly Detection -> Intake: the error rate is back below the threshold. */
public record AnomalyCleared(UUID applicationId, UUID environmentId, String type, Instant at) {
}
