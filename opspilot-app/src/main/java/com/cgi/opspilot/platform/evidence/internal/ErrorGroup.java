package com.cgi.opspilot.platform.evidence.internal;

record ErrorGroup(String logger, String message, long count, String firstSeen, String lastSeen,
                         String sample) {
}
