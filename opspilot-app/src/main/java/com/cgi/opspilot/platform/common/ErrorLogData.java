package com.cgi.opspilot.platform.common;

import java.time.Instant;

public record ErrorLogData(String source, Instant time, String message) {
}
