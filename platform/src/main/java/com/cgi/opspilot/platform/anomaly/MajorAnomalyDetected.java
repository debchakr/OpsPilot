package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.common.ErrorStats;

import java.util.List;
import java.util.UUID;

public record MajorAnomalyDetected (String eventId, UUID anomalyEventId, UUID applicationId, String appName,
                                    long errorCount, int threshold, List<ErrorStats> stats) {
        }
