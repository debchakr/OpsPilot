package com.cgi.opspilot.platform.anomaly;

import java.time.Instant;
import java.util.UUID;

/** Anomaly Detection -> Intake: new errors since the last reading reached the threshold. */
public record AnomalyConfirmed(UUID applicationId, String type, String reason,
                               double value, double threshold, int windowSeconds, Instant at) {
}
