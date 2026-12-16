package com.cgi.opspilot.platform.registry;

import java.util.List;

/** Result of a dry run: nothing is saved. */
public record ValidationReport(boolean valid, List<String> problems, List<EnvCheck> environments) {
    public record EnvCheck(String environment, String health, long responseTimeMs, String error) {
    }
}
