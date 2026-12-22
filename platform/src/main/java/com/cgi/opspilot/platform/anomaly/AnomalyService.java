package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Anomaly Detection owns the decision. Spring Boot Admin sends the cumulative error counter; the
 * number of new errors since the previous reading is compared with the environment's threshold.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

  public static final String TYPE = "ERROR_SPIKE";
  public static final String ANOMALY_STATUS_NORMAL = "NORMAL";
  public static final String ANOMALY_STATUS_ANOMALY = "ANOMALY";

  private final JdbcTemplate jdbc;
  private final EnvironmentRepository environments;
  private final ApplicationEventPublisher events;

  @ApplicationModuleListener
  void on(MetricEventReceived m) {
    EnvironmentEntity env = environments.findById(m.environmentId()).orElse(null);
    if (env == null) {
      return;
    }
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT status, last_value FROM anomaly_state WHERE environment_id = ?",
            m.environmentId());

    String status = ANOMALY_STATUS_NORMAL;
    double delta = 0;
    if (rows.isEmpty()) {

      jdbc.update(
          "INSERT INTO anomaly_state (environment_id, status, last_value, last_at, last_delta) "
              + "VALUES (?, 'NORMAL', ?, ?, 0)",
          m.environmentId(),
          m.value(),
          Timestamp.from(m.at()));
      log.info("Baseline stored for {}: {}", env.getName(), m.value());
      return;
    }

    status = (String) rows.get(0).get("status");
    double last = ((Number) rows.get(0).get("last_value")).doubleValue();

    delta = m.value() >= last ? m.value() - last : m.value();

    int threshold = env.getErrorThreshold() > 0 ? env.getErrorThreshold() : 20;
    boolean breach = delta >= threshold;

    String newStatus = status;
    if (breach && ANOMALY_STATUS_NORMAL.equals(status)) {
      newStatus = ANOMALY_STATUS_ANOMALY;
    } else if (!breach && ANOMALY_STATUS_ANOMALY.equals(status)) {
      newStatus = ANOMALY_STATUS_NORMAL;
    }
    jdbc.update(
        "UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
            + "WHERE environment_id = ?",
        newStatus,
        m.value(),
        Timestamp.from(m.at()),
        delta,
        m.environmentId());

    if (breach && ANOMALY_STATUS_NORMAL.equals(status)) {
      String reason =
          String.format(
              "%.0f new errors since the last reading (threshold %d, metric %s)",
              delta, threshold, m.metric());
      log.warn("Anomaly confirmed for {}: {}", env.getName(), reason);
      events.publishEvent(
          new AnomalyConfirmed(
              m.applicationId(),
              m.environmentId(),
              TYPE,
              reason,
              delta,
              threshold,
              env.getWindowSeconds(),
              m.at()));
    } else if (!breach && ANOMALY_STATUS_ANOMALY.equals(status)) {
      log.info("Anomaly cleared for {}", env.getName());
      events.publishEvent(new AnomalyCleared(m.applicationId(), m.environmentId(), TYPE, m.at()));
    }
  }

    public List<Map<String, Object>> fetchAnomalyState() {
      return jdbc.queryForList(
              "SELECT s.environment_id, a.name AS application, e.name AS environment, "
                      + "s.status, s.last_value, s.last_delta, s.last_at, e.error_threshold "
                      + "FROM anomaly_state s JOIN environments e ON e.id = s.environment_id "
                      + "JOIN applications a ON a.id = e.application_id ORDER BY a.name, e.name");
    }
}
