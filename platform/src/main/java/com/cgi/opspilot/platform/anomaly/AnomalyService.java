package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

/**
 * Anomaly Detection owns the decision. Spring Boot Admin sends the cumulative error counter;
 * the number of new errors since the previous reading is compared with the application's threshold.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

    public static final String TYPE = "ERROR_SPIKE";

    private final JdbcTemplate jdbc;
    private final ApplicationRepository applications;
    private final ApplicationEventPublisher events;

    @ApplicationModuleListener
    void on(MetricEventReceived m) {
        ApplicationEntity app = applications.findById(m.applicationId()).orElse(null);
        if (app == null) {
            log.warn("Metric reading ignored: application {} no longer exists", m.applicationId());
            return;
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT status, last_value FROM anomaly_state WHERE application_id = ?", m.applicationId());

        String status = "NORMAL";
        double delta = 0;
        if (rows.isEmpty()) {
            // First reading is the baseline: nothing to compare with yet.
            jdbc.update("INSERT INTO anomaly_state (application_id, status, last_value, last_at, last_delta) "
                    + "VALUES (?, 'NORMAL', ?, ?, 0)", m.applicationId(), m.value(), Timestamp.from(m.at()));
            log.info("Baseline stored for {}: {}", app.getName(), m.value());
            return;
        }
        status = (String) rows.get(0).get("status");
        double last = ((Number) rows.get(0).get("last_value")).doubleValue();
        // A counter that went down means the application restarted: count from zero again.
        delta = m.value() >= last ? m.value() - last : m.value();

        int threshold = app.getErrorThreshold();
        boolean breach = delta >= threshold;

        String newStatus = status;
        if (breach && "NORMAL".equals(status)) {
            newStatus = "ANOMALY";
        } else if (!breach && "ANOMALY".equals(status)) {
            newStatus = "NORMAL";
        }
        jdbc.update("UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
                + "WHERE application_id = ?", newStatus, m.value(), Timestamp.from(m.at()), delta, m.applicationId());

        if (breach && "NORMAL".equals(status)) {
            String reason = String.format("%.0f new errors since the last reading (threshold %d, metric %s)",
                    delta, threshold, m.metric());
            log.warn("Anomaly confirmed for {}: {}", app.getName(), reason);
            events.publishEvent(new AnomalyConfirmed(m.applicationId(), TYPE, reason,
                    delta, threshold, app.getWindowSeconds(), m.at()));
        } else if (!breach && "ANOMALY".equals(status)) {
            log.info("Anomaly cleared for {}", app.getName());
            events.publishEvent(new AnomalyCleared(m.applicationId(), TYPE, m.at()));
        }
    }
}
