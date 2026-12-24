package com.cgi.opspilot.platform.analysis;

import java.util.List;

/**
 * Spring AI mapping the JSON to record
 * proposedAction = NONE | RESTART_APP; human approve provided
 */
public record InvestigationResult(String rootCause,
                                  String confidence,              // HIGH | MEDIUM | LOW
                                  List<String> recommendedActions,
                                  List<String> whereToLookNext,
                                  String proposedAction) {
}
