package com.cgi.opspilot.platform.events;

import java.time.Instant;
import java.util.UUID;

/** Intake -> Anomaly Detection: one raw metric reading sent by Spring Boot Admin. */
public record MetricEventReceived(UUID applicationId, UUID environmentId, String metric,
                                  double value, Instant at) {
}
