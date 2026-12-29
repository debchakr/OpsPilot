package com.cgi.opspilot.platform.anomaly.internal;

import com.cgi.opspilot.platform.anomaly.AnomalyCleared;
import com.cgi.opspilot.platform.anomaly.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnomalyServiceTest {

    @Mock private AnomalyStateRepository anomalyStateRepository;
    @Mock private ApplicationLookup applicationLookup;
    @Mock private ApplicationEventPublisher eventPublisher;

    private final UUID applicationId = UUID.randomUUID();
    private final Instant readingTime = Instant.parse("2026-01-01T10:00:00Z");
    private AnomalyService anomalyService;

    @BeforeEach
    void setUp() {
        ApplicationDetails application = new ApplicationDetails(applicationId, "orders", true, 3, 120);
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        anomalyService = new AnomalyService(anomalyStateRepository, applicationLookup, eventPublisher);
    }

    @Test
    void firstReadingStoresAnApplicationBaselineWithoutAnAnomaly() {
        when(anomalyStateRepository.findByApplicationId(applicationId)).thenReturn(Optional.empty());
        MetricEventReceived metricReading = new MetricEventReceived(applicationId, "errors", 10, readingTime);

        anomalyService.onMetricEventReceived(metricReading);

        verify(anomalyStateRepository).storeBaseline(metricReading);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void exactApplicationThresholdConfirmsAnAnomalyWithItsConfiguredWindow() {
        when(anomalyStateRepository.findByApplicationId(applicationId))
                .thenReturn(Optional.of(new AnomalyState("NORMAL", 10)));
        MetricEventReceived metricReading = new MetricEventReceived(applicationId, "errors", 13, readingTime);

        anomalyService.onMetricEventReceived(metricReading);

        ArgumentCaptor<AnomalyConfirmed> confirmedEvent = ArgumentCaptor.forClass(AnomalyConfirmed.class);
        verify(eventPublisher).publishEvent(confirmedEvent.capture());
        assertThat(confirmedEvent.getValue().applicationId()).isEqualTo(applicationId);
        assertThat(confirmedEvent.getValue().type()).isEqualTo("ERROR_SPIKE");
        assertThat(confirmedEvent.getValue().reason())
                .isEqualTo("3 new errors since the last reading (threshold 3, metric errors)");
        assertThat(confirmedEvent.getValue().value()).isEqualTo(3);
        assertThat(confirmedEvent.getValue().threshold()).isEqualTo(3);
        assertThat(confirmedEvent.getValue().windowSeconds()).isEqualTo(120);
        assertThat(confirmedEvent.getValue().at()).isEqualTo(readingTime);
        verify(anomalyStateRepository).updateState(metricReading, "ANOMALY", 3);
    }

    @Test
    void counterResetBelowThresholdClearsTheApplicationAnomaly() {
        when(anomalyStateRepository.findByApplicationId(applicationId))
                .thenReturn(Optional.of(new AnomalyState("ANOMALY", 100)));
        MetricEventReceived metricReading = new MetricEventReceived(applicationId, "errors", 2, readingTime);

        anomalyService.onMetricEventReceived(metricReading);

        verify(eventPublisher).publishEvent(new AnomalyCleared(applicationId, "ERROR_SPIKE", readingTime));
        verify(anomalyStateRepository).updateState(metricReading, "NORMAL", 2);
    }

    @ParameterizedTest
    @CsvSource({"NORMAL, 12, 2", "NORMAL, 10, 0", "ANOMALY, 13, 3", "ANOMALY, 14, 4"})
    void unchangedStatusUpdatesTheCounterWithoutPublishingAnEvent(String previousStatus,
                                                                 double currentCounterValue, double newErrorCount) {
        when(anomalyStateRepository.findByApplicationId(applicationId))
                .thenReturn(Optional.of(new AnomalyState(previousStatus, 10)));
        MetricEventReceived metricReading = new MetricEventReceived(applicationId, "errors", currentCounterValue, readingTime);

        anomalyService.onMetricEventReceived(metricReading);

        verify(anomalyStateRepository).updateState(metricReading, previousStatus, newErrorCount);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void missingApplicationDoesNotReadOrUpdateAnomalyState() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.empty());

        anomalyService.onMetricEventReceived(new MetricEventReceived(applicationId, "errors", 10, readingTime));

        verifyNoInteractions(anomalyStateRepository, eventPublisher);
    }
}
