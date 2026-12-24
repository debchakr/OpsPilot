package com.cgi.opspilot.platform.registry.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder(toBuilder = true)
@Schema(
    description =
        "Application settings. PUT replaces all writable settings; omitted settings use defaults.")
public record ApplicationRequest(
    @NotBlank @Size(max = 100) String name,
    @Size(max = 500) String description,
    @Size(max = 100) String ownerTeam,
    @Schema(
            description = "Git repository URL (HTTPS or SSH)",
            example = "https://github.com/acme/orders.git")
        @Size(max = 500)
        String gitUrl,
    @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL") String criticality,
    @Schema(
            description =
                "Whether to process metric readings for this application; defaults to true")
        Boolean enabled,
    @Positive Integer errorThreshold,
    @Positive Integer windowSeconds) {}
