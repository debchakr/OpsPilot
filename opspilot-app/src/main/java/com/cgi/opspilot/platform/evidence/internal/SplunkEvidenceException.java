package com.cgi.opspilot.platform.evidence.internal;

class SplunkEvidenceException extends RuntimeException {

    SplunkEvidenceException(String message) {
        super(message);
    }

    SplunkEvidenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
