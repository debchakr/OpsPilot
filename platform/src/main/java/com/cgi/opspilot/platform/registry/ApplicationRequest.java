package com.cgi.opspilot.platform.registry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApplicationRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Size(max = 100) String ownerTeam,
        @Size(max = 500) String runbookUrl) {
}
