package com.cgi.opspilot.platform.evidence;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
class EvidenceRepository {

  private final JdbcTemplate jdbc;

  void insert(
      UUID incidentId,
      String source,
      String status,
      int groups,
      String summary,
      Instant from,
      Instant to) {
    jdbc.update(
        "INSERT INTO evidence_records (id, incident_id, source, status, group_count, summary, "
            + "window_from, window_to) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        UUID.randomUUID(),
        incidentId,
        source,
        status,
        groups,
        summary,
        Timestamp.from(from),
        Timestamp.from(to));
  }

  int deleteOlderThan(int days) {
    return jdbc.update(
        "DELETE FROM evidence_records WHERE collected_at < now() - make_interval(days => ?)", days);
  }

  List<Map<String, Object>> findIncidenceEvidences(UUID incidentId) {
    return jdbc.queryForList(
        "SELECT id, incident_id, source, status, group_count, summary, window_from, "
            + "window_to, collected_at FROM evidence_records WHERE incident_id = ? ORDER BY collected_at",
        incidentId);
  }
}
