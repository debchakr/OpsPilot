package com.cgi.opspilot.platform.events;

import java.util.UUID;

/** Registry -> others: a new application was registered. */
public record ApplicationRegistered(UUID applicationId, String name) {
}
