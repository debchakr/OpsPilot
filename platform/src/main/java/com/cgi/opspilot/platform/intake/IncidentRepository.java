package com.cgi.opspilot.platform.intake;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class IncidentRepository {

  private static final RowMapper<Incident> MAPPER =
      (rs, i) -> {
        Timestamp closed = rs.getTimestamp("closed_at");
        Timestamp recovered = rs.getTimestamp("recovered_at");
        return new Incident(
            rs.getObject("id", UUID.class),
            rs.getObject("application_id", UUID.class),
            rs.getObject("environment_id", UUID.class),
            rs.getString("source"),
            rs.getString("type"),
            rs.getString("status"),
            rs.getString("summary"),
            rs.getTimestamp("opened_at").toInstant(),
            rs.getTimestamp("last_event_at").toInstant(),
            closed == null ? null : closed.toInstant(),
            recovered == null ? null : recovered.toInstant(),
            rs.getInt("event_count"));
      };

  private final JdbcTemplate jdbc;

  public Incident insert(
      UUID applicationId, UUID environmentId, String source, String type, String summary) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO incidents (id, application_id, environment_id, source, type, summary) "
            + "VALUES (?, ?, ?, ?, ?, ?)",
        id,
        applicationId,
        environmentId,
        source,
        type,
        truncate(summary));
    return findIncidentByIncidentId(id).orElseThrow();
  }

  public Optional<Incident> findIncidentByIncidentId(UUID incidentId) {
    return jdbc.query("SELECT * FROM incidents WHERE id = ?", MAPPER, incidentId).stream()
        .findFirst();
  }

  public Optional<Incident> findOpenIncidents(UUID applicationId, String type) {
    return jdbc
        .query(
            "SELECT * FROM incidents WHERE application_id = ? AND type = ? "
                + "AND status IN ('OPEN', 'RECOVERED') ORDER BY opened_at DESC",
            MAPPER,
            applicationId,
            type)
        .stream()
        .findFirst();
  }

  public List<Incident> listAllIncidentsByStatusAndLimit(String status, int limit) {
    if (status == null || status.isBlank()) {
      return jdbc.query("SELECT * FROM incidents ORDER BY opened_at DESC LIMIT ?", MAPPER, limit);
    }
    return jdbc.query(
        "SELECT * FROM incidents WHERE status = ? ORDER BY opened_at DESC LIMIT ?",
        MAPPER,
        status.toUpperCase(),
        limit);
  }

  List<Map<String, Object>> findIncidenceEvidences(UUID incidentId) {
    return jdbc.queryForList(
        "SELECT id, incident_id, source, status, group_count, summary, window_from, "
            + "window_to, collected_at FROM evidence_records WHERE incident_id = ? ORDER BY collected_at",
        incidentId);
  }

  public void touch(UUID id, String summary) {
    jdbc.update(
        "UPDATE incidents SET status = 'OPEN', recovered_at = NULL, last_event_at = now(), "
            + "event_count = event_count + 1, summary = ? WHERE id = ?",
        truncate(summary),
        id);
  }

  public int updateIncidentRecovered(UUID applicationId, String type) {
    return jdbc.update(
        "UPDATE incidents SET status = 'RECOVERED', recovered_at = now() "
            + "WHERE application_id = ? AND type = ? AND status = 'OPEN'",
        applicationId,
        type);
  }

  public boolean updateIncidentClose(UUID id) {
    return jdbc.update(
            "UPDATE incidents SET status = 'CLOSED', closed_at = now() "
                + "WHERE id = ? AND status <> 'CLOSED'",
            id)
        > 0;
  }

  private static String truncate(String value) {
    return value == null ? "" : (value.length() <= 500 ? value : value.substring(0, 500));
  }
}
