package com.cgi.opspilot.platform.analysis;

import java.util.UUID;

public record InvestigationCompleted(UUID investigationId, UUID applicationId, String appName,
                                     long errorCount, InvestigationResult result) {
}
