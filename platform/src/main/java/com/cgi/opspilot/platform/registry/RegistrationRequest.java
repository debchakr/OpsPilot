package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** One call that registers an application together with its environments. */
public record RegistrationRequest(
        @Valid @jakarta.validation.constraints.NotNull AppPart application,
        @Valid @NotEmpty List<EnvPart> environments) {

    public record AppPart(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @Size(max = 100) String ownerTeam,
            @Pattern(regexp = "LOW|MEDIUM|HIGH|CRITICAL", message = "must be LOW, MEDIUM, HIGH or CRITICAL") String criticality,
            @Size(max = 500) String runbookUrl,
            List<String> notificationTargets) {
    }

    public record EnvPart(
            @NotBlank @Size(max = 50) String name,
            @NotBlank @Pattern(regexp = "^https?://.+", message = "must start with http:// or https://") String baseUrl,
            String healthPath,
            String metricsPath,
            @Size(max = 100) String springBootAdminName,
            @Size(max = 100) String metricName,
            @Size(max = 100) String metricTag,
            Integer errorThreshold,
            Integer windowSeconds,
            @Size(max = 1000) String logSearch,
            DeploymentSource deploymentSource,
            @Size(max = 200) String secretRef) {
    }
}
