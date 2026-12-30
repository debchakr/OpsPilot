//package com.cgi.opspilot.platform.anomaly;
//
//import com.cgi.opspilot.platform.events.AnomalyCleared;
//import com.cgi.opspilot.platform.events.AnomalyConfirmed;
//import com.cgi.opspilot.platform.events.MetricEventReceived;
//import com.cgi.opspilot.platform.registry.EnvironmentEntity;
//import com.cgi.opspilot.platform.registry.EnvironmentRepository;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.context.ApplicationEventPublisher;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.modulith.events.ApplicationModuleListener;
//import org.springframework.stereotype.Service;
//
//import java.sql.Timestamp;
//import java.util.List;
//import java.util.Map;
//
///**
// * Anomaly Detection owns the decision. Spring Boot Admin sends the cumulative error counter;
// * the number of new errors since the previous reading is compared with the environment's threshold.
// */
//@Service
//@RequiredArgsConstructor
//@Slf4j
//public class AnomalyService {
//
//    public static final String TYPE = "ERROR_SPIKE";
//
//    private final JdbcTemplate jdbc;
//    private final EnvironmentRepository environments;
//    private final ApplicationEventPublisher events;
//
//    @ApplicationModuleListener
//    void on(MetricEventReceived m) {
//        EnvironmentEntity env = environments.findById(m.environmentId()).orElse(null);
//        if (env == null) {
//            return;
//        }
//        List<Map<String, Object>> rows = jdbc.queryForList(
//                "SELECT status, last_value FROM anomaly_state WHERE environment_id = ?", m.environmentId());
//
//        String status = "NORMAL";
//        double delta = 0;
//        if (rows.isEmpty()) {
//            // First reading is the baseline: nothing to compare with yet.
//            jdbc.update("INSERT INTO anomaly_state (environment_id, status, last_value, last_at, last_delta) "
//                    + "VALUES (?, 'NORMAL', ?, ?, 0)", m.environmentId(), m.value(), Timestamp.from(m.at()));
//            log.info("Baseline stored for {}: {}", env.getName(), m.value());
//            return;
//        }
//        status = (String) rows.get(0).get("status");
//        double last = ((Number) rows.get(0).get("last_value")).doubleValue();
//        // A counter that went down means the application restarted: count from zero again.
//        delta = m.value() >= last ? m.value() - last : m.value();
//
//        int threshold = env.getErrorThreshold() > 0 ? env.getErrorThreshold() : 20;
//        boolean breach = delta >= threshold;
//
//        String newStatus = status;
//        if (breach && "NORMAL".equals(status)) {
//            newStatus = "ANOMALY";
//        } else if (!breach && "ANOMALY".equals(status)) {
//            newStatus = "NORMAL";
//        }
//        jdbc.update("UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
//                + "WHERE environment_id = ?", newStatus, m.value(), Timestamp.from(m.at()), delta, m.environmentId());
//
//        if (breach && "NORMAL".equals(status)) {
//            String reason = String.format("%.0f new errors since the last reading (threshold %d, metric %s)",
//                    delta, threshold, m.metric());
//            log.warn("Anomaly confirmed for {}: {}", env.getName(), reason);
//            events.publishEvent(new AnomalyConfirmed(m.applicationId(), m.environmentId(), TYPE, reason,
//                    delta, threshold, env.getWindowSeconds(), m.at()));
//        } else if (!breach && "ANOMALY".equals(status)) {
//            log.info("Anomaly cleared for {}", env.getName());
//            events.publishEvent(new AnomalyCleared(m.applicationId(), m.environmentId(), TYPE, m.at()));
//        }
//    }
//}

package com.cgi.opspilot.platform.anomaly;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

    public static final String TYPE = "ERROR_SPIKE";
    private final AnomalyStateRepository anomalyStates;
    private final EnvironmentRepository environments;
    private final ApplicationEventPublisher events;

    @ApplicationModuleListener
    @Transactional
    void handleMetricEvent(MetricEventReceived metricEventReceived) {
        Optional<EnvironmentEntity> envOpt =
                environments.findById(metricEventReceived.environmentId());

        EnvironmentEntity env = envOpt.get();
        Optional<AnomalyState> existingState =
                anomalyStates.findById(metricEventReceived.environmentId());

        if (existingState.isEmpty()) {
            AnomalyState state = new AnomalyState();
            state.setEnvironmentId(metricEventReceived.environmentId());
            state.setStatus("NORMAL");
            state.setLastValue(metricEventReceived.value());
            state.setLastAt(metricEventReceived.at());
            state.setLastDelta(0.0);

            anomalyStates.save(state);
            log.info("Baseline stored for {}: {}", env.getName(), metricEventReceived.value());
            return;
        }

        AnomalyState state = existingState.get();

        String previousStatus = state.getStatus();
        double previousValue = state.getLastValue() == null ? 0 : state.getLastValue();

        double delta = metricEventReceived.value() >= previousValue
                ? metricEventReceived.value() - previousValue
                : metricEventReceived.value();

        int threshold = env.getErrorThreshold() > 0 ? env.getErrorThreshold() : 20;
        boolean breach = delta >= threshold;

        String newStatus = previousStatus;
        if (breach && "NORMAL".equals(previousStatus)) {
            newStatus = "ANOMALY";
        } else if (!breach && "ANOMALY".equals(previousStatus)) {
            newStatus = "NORMAL";
        }

        state.setStatus(newStatus);
        state.setLastValue(metricEventReceived.value());
        state.setLastAt(metricEventReceived.at());
        state.setLastDelta(delta);
        anomalyStates.save(state);

        if (breach && "NORMAL".equals(previousStatus)) {
            String reason = String.format(
                    "%.0f new errors since the last reading (threshold %d, metric %s)",
                    delta, threshold, metricEventReceived.metric());
            log.warn("Anomaly confirmed for {}: {}", env.getName(), reason);
            events.publishEvent(new AnomalyConfirmed(
                    metricEventReceived.applicationId(), metricEventReceived.environmentId(), TYPE, reason,
                    delta, threshold, env.getWindowSeconds(), metricEventReceived.at()));
        } else if (!breach && "ANOMALY".equals(previousStatus)) {
            log.info("Anomaly cleared for {}", env.getName());
            events.publishEvent(new AnomalyCleared(
                    metricEventReceived.applicationId(), metricEventReceived.environmentId(), TYPE, metricEventReceived.at()));
        }
    }
}