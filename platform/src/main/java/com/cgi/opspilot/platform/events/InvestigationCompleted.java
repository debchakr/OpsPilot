package com.cgi.opspilot.platform.events;

import java.util.UUID;

public record InvestigationCompleted(UUID incidentId, UUID investigationId, String status) {}
