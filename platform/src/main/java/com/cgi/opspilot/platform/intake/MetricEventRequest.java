package com.cgi.opspilot.platform.intake;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

/** Raw reading posted by Spring Boot Admin every 5 minutes. {@code environment} defaults to the only enabled one. */
public record MetricEventRequest(
        @NotBlank String application,
        String environment,
        String metric,
        @jakarta.validation.constraints.NotNull Double value,
        Instant timestamp) {
}
