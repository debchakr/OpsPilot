package com.cgi.opspilot.platform.events;

import java.time.Instant;
import java.util.UUID;

/** Anomaly Detection -> Intake: the error rate crossed the threshold. */
public record AnomalyConfirmed(
    UUID applicationId,
    UUID environmentId,
    String type,
    String reason,
    double value,
    double threshold,
    int windowSeconds,
    Instant at) {}
