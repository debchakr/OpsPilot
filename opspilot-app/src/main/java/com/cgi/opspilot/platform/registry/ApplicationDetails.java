package com.cgi.opspilot.platform.registry;

import java.util.UUID;

public record ApplicationDetails(
        UUID id,
        String name,
        boolean enabled,
        int errorThreshold,
        int windowSeconds) {
}
