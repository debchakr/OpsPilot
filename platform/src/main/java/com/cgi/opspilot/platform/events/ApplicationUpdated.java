package com.cgi.opspilot.platform.events;

import java.util.UUID;

/** Registry -> others: an application's settings or status changed. */
public record ApplicationUpdated(UUID applicationId, String name) {
}
