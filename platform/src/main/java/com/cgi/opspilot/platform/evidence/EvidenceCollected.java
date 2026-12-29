package com.cgi.opspilot.platform.evidence;

import java.util.UUID;

/** Announces the stored evidence summary for an incident. */
public record EvidenceCollected(UUID incidentId, String source, String status, int groupCount) {
}
