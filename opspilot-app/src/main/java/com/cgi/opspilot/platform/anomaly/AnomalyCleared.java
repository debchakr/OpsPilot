package com.cgi.opspilot.platform.anomaly;

import java.time.Instant;
import java.util.UUID;

/** Anomaly Detection -> Intake: new errors since the last reading are below the threshold. */
public record AnomalyCleared(UUID applicationId, String type, Instant at) {
}
