package com.cgi.opspilot.platform.anomaly;

import java.time.Instant;
import java.util.UUID;

public record AnomalyStateView(
        UUID environmentId,
        String application,
        String environment,
        String status,
        Double lastValue,
        Double lastDelta,
        Instant lastAt,
        Integer errorThreshold
) {}