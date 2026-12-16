package com.cgi.opspilot.platform.evidence;

/** One group of identical errors: the unit of evidence. The full logs stay in Splunk. */
public record ErrorGroup(String logger, String message, long count, String firstSeen, String lastSeen,
                         String sample) {
}
