package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.OpspilotConstants;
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

import static com.cgi.opspilot.platform.OpspilotConstants.ANOMALY_STATUS_ANOMALY;
import static com.cgi.opspilot.platform.OpspilotConstants.ANOMALY_STATUS_NORMAL;

/**
 * Anomaly Detection owns the decision. Spring Boot Admin sends the cumulative error counter; the
 * number of new errors since the previous reading is compared with the environment's threshold.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

  private final JdbcTemplate jdbc;
  private final EnvironmentRepository environments;
  private final ApplicationEventPublisher events;

  @ApplicationModuleListener
  void on(MetricEventReceived metricEventReceived) {
    EnvironmentEntity environmentEntity = environments.findById(metricEventReceived.environmentId()).orElse(null);
    if (environmentEntity == null) {
      return;
    }
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT status, last_value FROM anomaly_state WHERE environment_id = ?",
            metricEventReceived.environmentId());

    String status = ANOMALY_STATUS_NORMAL;
    double delta = 0;
    if (rows.isEmpty()) {

      jdbc.update(
          "INSERT INTO anomaly_state (environment_id, status, last_value, last_at, last_delta) "
              + "VALUES (?, 'NORMAL', ?, ?, 0)",
          metricEventReceived.environmentId(),
          metricEventReceived.value(),
          Timestamp.from(metricEventReceived.at()));
      log.info("Baseline stored for {}: {}", environmentEntity.getName(), metricEventReceived.value());
      return;
    }

    status = (String) rows.get(0).get("status");
    double last = ((Number) rows.get(0).get("last_value")).doubleValue();

    delta = metricEventReceived.value() >= last ? metricEventReceived.value() - last : metricEventReceived.value();

    int threshold = environmentEntity.getErrorThreshold() > 0 ? environmentEntity.getErrorThreshold() : 20;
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
        metricEventReceived.value(),
        Timestamp.from(metricEventReceived.at()),
        delta,
        metricEventReceived.environmentId());

    if (breach && ANOMALY_STATUS_NORMAL.equals(status)) {
      String reason =
          String.format(
              "%.0f new errors since the last reading (threshold %d, metric %s)",
              delta, threshold, metricEventReceived.metric());
      log.warn("Anomaly confirmed for {}: {}", environmentEntity.getName(), reason);
      events.publishEvent(
          new AnomalyConfirmed(
              metricEventReceived.applicationId(),
              metricEventReceived.environmentId(),
              OpspilotConstants.ANOMALY_TYPE,
              reason,
              delta,
              threshold,
              environmentEntity.getWindowSeconds(),
              metricEventReceived.at()));
    } else if (!breach && ANOMALY_STATUS_ANOMALY.equals(status)) {
      log.info("Anomaly cleared for {}", environmentEntity.getName());
      events.publishEvent(new AnomalyCleared(metricEventReceived.applicationId(), metricEventReceived.environmentId(), TYPE, metricEventReceived.at()));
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
