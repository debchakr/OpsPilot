package com.cgi.opspilot.platform.events;

import java.util.UUID;

/** Evidence Collection -> (later) Knowledge, Investigation, Notification. */
public record EvidenceCollected(UUID incidentId, String source, String status, int groupCount) {
}
