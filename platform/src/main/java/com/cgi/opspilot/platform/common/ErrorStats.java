package com.cgi.opspilot.platform.common;

import java.util.List;

public record ErrorStats(String source, long errorCount, List<ErrorSample> samples) {

    public static ErrorStats empty(String source) {
        return new ErrorStats(source, 0, List.of());
    }
}