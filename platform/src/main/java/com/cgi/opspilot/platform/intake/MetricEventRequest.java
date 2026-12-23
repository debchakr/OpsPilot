package com.cgi.opspilot.platform.intake;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Raw reading posted by Spring Boot Admin every 5 minutes for an application. */
public record MetricEventRequest(
        @NotBlank String application,
        @NotBlank String metric,
        @jakarta.validation.constraints.NotNull Double value,
        Instant timestamp) {
}
