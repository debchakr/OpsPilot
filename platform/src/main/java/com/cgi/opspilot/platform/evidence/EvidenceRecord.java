package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.events.IncidentOpened;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public record EvidenceRecord(
    IncidentOpened incident, String source, String status, List<ErrorGroup> groups, String error) {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  public String getEvidenceSummary() {
    try {
      return MAPPER.writeValueAsString(
          error == null ? Map.of("groups", groups) : Map.of("groups", groups, "error", error));
    } catch (JacksonException e) {
      return "{}";
    }
  }
}
