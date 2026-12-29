package com.cgi.opspilot.platform.common;

import java.util.List;

/** Error count for source, ErrorLogData for the LLM. */
public record ErrorStats(String source, long errorCount, List<ErrorLogData> errorLogData) {

    public static ErrorStats empty(String source) {

        return new ErrorStats(source, 0, List.of());
    }
}
