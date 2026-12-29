package com.cgi.opspilot.platform.anomaly.internal;

import com.cgi.opspilot.platform.IntegrationTestBase;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AnomalyStateRepositoryIT extends IntegrationTestBase {

    @Autowired
    private AnomalyStateRepository anomalyStateRepository;

    @Test
    void baselineAndSubsequentReadingPersistTheCounterStatusTimeAndNewErrorCount() {
        UUID applicationId = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, name) VALUES (?, 'orders')", applicationId);
        Instant baselineTime = Instant.parse("2026-01-01T10:00:00Z");
        MetricEventReceived baselineReading = new MetricEventReceived(applicationId, "errors", 10, baselineTime);

        assertThat(anomalyStateRepository.findByApplicationId(applicationId)).isEmpty();

        anomalyStateRepository.storeBaseline(baselineReading);

        assertThat(anomalyStateRepository.findByApplicationId(applicationId))
                .contains(new AnomalyState("NORMAL", 10));
        assertThat(jdbc.queryForMap("SELECT last_at, last_delta FROM anomaly_state WHERE application_id = ?", applicationId))
                .containsEntry("last_at", Timestamp.from(baselineTime))
                .containsEntry("last_delta", 0.0);

        Instant subsequentReadingTime = baselineTime.plusSeconds(60);
        MetricEventReceived subsequentReading = new MetricEventReceived(applicationId, "errors", 13, subsequentReadingTime);

        anomalyStateRepository.updateState(subsequentReading, "ANOMALY", 3);

        assertThat(anomalyStateRepository.findByApplicationId(applicationId))
                .contains(new AnomalyState("ANOMALY", 13));
        assertThat(jdbc.queryForMap("SELECT last_at, last_delta FROM anomaly_state WHERE application_id = ?", applicationId))
                .containsEntry("last_at", Timestamp.from(subsequentReadingTime))
                .containsEntry("last_delta", 3.0);
    }
}
