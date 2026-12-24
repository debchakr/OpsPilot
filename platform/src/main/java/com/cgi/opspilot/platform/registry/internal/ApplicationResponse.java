package com.cgi.opspilot.platform.registry.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder(toBuilder = true)
@Schema(description = "Application resource with monitoring settings")
public record ApplicationResponse(
        UUID id,
        String name,
        String description,
        String ownerTeam,
        String gitUrl,
        Instant createdAt,
        String criticality,
        boolean enabled,
        int errorThreshold,
        int windowSeconds) {
}
