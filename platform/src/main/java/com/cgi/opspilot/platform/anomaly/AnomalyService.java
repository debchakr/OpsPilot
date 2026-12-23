package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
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
 * number of new errors since the previous reading is compared with the application's threshold.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

  public static final String TYPE = "ERROR_SPIKE";
  public static final String ANOMALY_STATUS_NORMAL = "NORMAL";
  public static final String ANOMALY_STATUS_ANOMALY = "ANOMALY";

  private final JdbcTemplate jdbc;
  private final ApplicationRepository applications;
  private final ApplicationEventPublisher eventPublisher;

  @ApplicationModuleListener
  void onMetricEventReceived(MetricEventReceived metricEventReceived) {
    ApplicationEntity application =
        applications.findById(metricEventReceived.applicationId()).orElse(null);
    if (application == null) {
      log.warn(
          "Metric reading ignored: application {} no longer exists",
          metricEventReceived.applicationId());
      return;
    }
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "SELECT status, last_value FROM anomaly_state WHERE application_id = ?",
            metricEventReceived.applicationId());

    String status = ANOMALY_STATUS_NORMAL;
    double delta = 0;
    if (rows.isEmpty()) {
      // First reading is the baseline: nothing to compare with yet.
      jdbc.update(
          "INSERT INTO anomaly_state (application_id, status, last_value, last_at, last_delta) "
              + "VALUES (?, 'NORMAL', ?, ?, 0)",
          metricEventReceived.applicationId(),
          metricEventReceived.value(),
          Timestamp.from(metricEventReceived.at()));
      log.info("Baseline stored for {}: {}", application.getName(), metricEventReceived.value());
      return;
    }
    status = (String) rows.get(0).get("status");
    double last = ((Number) rows.get(0).get("last_value")).doubleValue();
    // A counter that went down means the application restarted: count from zero again.
    delta =
        metricEventReceived.value() >= last
            ? metricEventReceived.value() - last
            : metricEventReceived.value();

    int threshold = application.getErrorThreshold();
    boolean breach = delta >= threshold;

    String newStatus = status;
    if (breach && ANOMALY_STATUS_NORMAL.equals(status)) {
      newStatus = ANOMALY_STATUS_ANOMALY;
    } else if (!breach && ANOMALY_STATUS_ANOMALY.equals(status)) {
      newStatus = ANOMALY_STATUS_NORMAL;
    }
    jdbc.update(
        "UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
            + "WHERE application_id = ?",
        newStatus,
        metricEventReceived.value(),
        Timestamp.from(metricEventReceived.at()),
        delta,
        metricEventReceived.applicationId());

    if (breach && ANOMALY_STATUS_NORMAL.equals(status)) {
      String reason =
          String.format(
              "%.0f new errors since the last reading (threshold %d, metric %s)",
              delta, threshold, metricEventReceived.metric());
      log.warn("Anomaly confirmed for {}: {}", application.getName(), reason);
      eventPublisher.publishEvent(
          new AnomalyConfirmed(
              metricEventReceived.applicationId(),
              TYPE,
              reason,
              delta,
              threshold,
              application.getWindowSeconds(),
              metricEventReceived.at()));
    } else if (!breach && ANOMALY_STATUS_ANOMALY.equals(status)) {
      log.info("Anomaly cleared for {}", application.getName());
      eventPublisher.publishEvent(
          new AnomalyCleared(metricEventReceived.applicationId(), TYPE, metricEventReceived.at()));
    }
  }

  public List<Map<String, Object>> fetchAnomalyState() {
    return jdbc.queryForList(
        "SELECT s.application_id, a.name AS application, "
            + "s.status, s.last_value, s.last_delta, s.last_at, a.error_threshold "
            + "FROM anomaly_state s JOIN applications a ON a.id = s.application_id ORDER BY a.name");
  }
}
