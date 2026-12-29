package com.cgi.opspilot.platform.anomaly.internal;

import com.cgi.opspilot.platform.anomaly.AnomalyCleared;
import com.cgi.opspilot.platform.anomaly.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnomalyService {

    private static final String ERROR_SPIKE_TYPE = "ERROR_SPIKE";
    private static final String NORMAL_STATUS = "NORMAL";
    private static final String ANOMALY_STATUS = "ANOMALY";

    private final AnomalyStateRepository anomalyStateRepository;
    private final ApplicationLookup applicationLookup;
    private final ApplicationEventPublisher eventPublisher;

    @ApplicationModuleListener
    void onMetricEventReceived(MetricEventReceived metricReading) {
        ApplicationDetails application = applicationLookup.findById(metricReading.applicationId()).orElse(null);
        if (application == null) {
            log.warn("Metric reading ignored: application {} no longer exists", metricReading.applicationId());
            return;
        }

        Optional<AnomalyState> previousState = anomalyStateRepository.findByApplicationId(metricReading.applicationId());
        if (previousState.isEmpty()) {
            anomalyStateRepository.storeBaseline(metricReading);
            log.info("Baseline stored for {}: {}", application.name(), metricReading.value());
            return;
        }

        evaluateReading(application, metricReading, previousState.get());
    }

    private void evaluateReading(ApplicationDetails application, MetricEventReceived metricReading, AnomalyState previousState) {
        double newErrorCount = calculateNewErrorCount(previousState.counterValue(), metricReading.value());
        boolean thresholdReached = newErrorCount >= application.errorThreshold();
        String currentStatus = determineCurrentStatus(previousState.status(), thresholdReached);

        anomalyStateRepository.updateState(metricReading, currentStatus, newErrorCount);

        if (NORMAL_STATUS.equals(previousState.status()) && ANOMALY_STATUS.equals(currentStatus)) {
            publishAnomalyConfirmed(application, metricReading, newErrorCount);
        } else if (ANOMALY_STATUS.equals(previousState.status()) && NORMAL_STATUS.equals(currentStatus)) {
            publishAnomalyCleared(application, metricReading);
        }
    }

    private double calculateNewErrorCount(double previousCounterValue, double currentCounterValue) {
        boolean counterContinuedWithoutReset = currentCounterValue >= previousCounterValue;
        return counterContinuedWithoutReset ? currentCounterValue - previousCounterValue : currentCounterValue;
    }

    private String determineCurrentStatus(String previousStatus, boolean thresholdReached) {
        if (thresholdReached && NORMAL_STATUS.equals(previousStatus)) {
            return ANOMALY_STATUS;
        }
        if (!thresholdReached && ANOMALY_STATUS.equals(previousStatus)) {
            return NORMAL_STATUS;
        }
        return previousStatus;
    }

    private void publishAnomalyConfirmed(ApplicationDetails application, MetricEventReceived metricReading, double newErrorCount) {
        String reason = String.format("%.0f new errors since the last reading (threshold %d, metric %s)",
                newErrorCount, application.errorThreshold(), metricReading.metric());
        log.warn("Anomaly confirmed for {}: {}", application.name(), reason);
        eventPublisher.publishEvent(new AnomalyConfirmed(metricReading.applicationId(), ERROR_SPIKE_TYPE, reason,
                newErrorCount, application.errorThreshold(), application.windowSeconds(), metricReading.at()));
    }

    private void publishAnomalyCleared(ApplicationDetails application, MetricEventReceived metricReading) {
        log.info("Anomaly cleared for {}", application.name());
        eventPublisher.publishEvent(new AnomalyCleared(metricReading.applicationId(), ERROR_SPIKE_TYPE, metricReading.at()));
    }
}
