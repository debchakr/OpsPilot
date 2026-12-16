package com.cgi.opspilot.platform.registry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnvironmentRequest(
        @NotBlank @Size(max = 50) String name,
        @NotBlank @Pattern(regexp = "^https?://.+", message = "must start with http:// or https://") String baseUrl,
        String healthPath,
        String metricsPath,
        DeploymentSource deploymentSource,
        @Size(max = 200) String secretRef,
        @Size(max = 1000) String logSearch,
        Boolean enabled) {
}
