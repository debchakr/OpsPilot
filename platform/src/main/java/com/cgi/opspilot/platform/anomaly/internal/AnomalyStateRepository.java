package com.cgi.opspilot.platform.anomaly.internal;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
class AnomalyStateRepository {

    private final JdbcTemplate jdbcTemplate;

    Optional<AnomalyState> findByApplicationId(UUID applicationId) {
        return jdbcTemplate.query(
                "SELECT status, last_value FROM anomaly_state WHERE application_id = ?",
                (resultSet, rowNumber) -> new AnomalyState(
                        resultSet.getString("status"), resultSet.getObject("last_value", Double.class)),
                applicationId).stream().findFirst();
    }

    void storeBaseline(MetricEventReceived metricReading) {
        jdbcTemplate.update("INSERT INTO anomaly_state (application_id, status, last_value, last_at, last_delta) "
                + "VALUES (?, 'NORMAL', ?, ?, 0)", metricReading.applicationId(),
                metricReading.value(), Timestamp.from(metricReading.at()));
    }

    void updateState(MetricEventReceived metricReading, String status, double newErrorCount) {
        jdbcTemplate.update("UPDATE anomaly_state SET status = ?, last_value = ?, last_at = ?, last_delta = ? "
                + "WHERE application_id = ?", status, metricReading.value(),
                Timestamp.from(metricReading.at()), newErrorCount, metricReading.applicationId());
    }
}
