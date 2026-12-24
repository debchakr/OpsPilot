package com.cgi.opspilot.platform.investigation;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Repository
@RequiredArgsConstructor
class InvestigationRepository {

  private final JdbcTemplate jdbc;
  private final ObjectMapper mapper;

  UUID insertInvestigation(
      UUID incidentId,
      String status,
      String probableCause,
      String confidence,
      String analysisJson,
      String model,
      int knowledgeHits,
      String error) {
    UUID InvestigationId = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO investigations (id, incident_id, status, probable_cause, confidence, analysis, "
            + "model, knowledge_hits, error) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
        InvestigationId,
        incidentId,
        status,
        probableCause,
        confidence,
        analysisJson,
        model,
        knowledgeHits,
        error == null ? null : (error.length() > 1000 ? error.substring(0, 1000) : error));
    return InvestigationId;
  }

  List<InvestigationView> findAllInvestigationsByIncidentIdDesc(UUID incidentId) {
    return jdbc.query(
        "SELECT * FROM investigations WHERE incident_id = ? ORDER BY created_at DESC",
        (rs, i) ->
            new InvestigationView(
                rs.getObject("id", UUID.class),
                rs.getObject("incident_id", UUID.class),
                rs.getString("status"),
                rs.getString("probable_cause"),
                rs.getString("confidence"),
                parse(rs.getString("analysis")),
                rs.getString("model"),
                rs.getInt("knowledge_hits"),
                rs.getString("error"),
                rs.getTimestamp("created_at").toInstant()),
        incidentId);
  }

  List<Map<String, Object>> findEvidencesByIncidentId(UUID incidentId) {
    return jdbc.queryForList(
        "SELECT source, status, group_count, summary FROM evidence_records "
            + "WHERE incident_id = ? ORDER BY collected_at",
        incidentId);
  }

  private JsonNode parse(String json) {
    try {
      return mapper.readTree(json == null ? "{}" : json);
    } catch (Exception e) {
      return mapper.createObjectNode();
    }
  }
}
