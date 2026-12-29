package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.anomaly.AnomalyCleared;
import com.cgi.opspilot.platform.anomaly.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.IncidentOpened;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Opens one incident per application and type when an anomaly is confirmed, and closes it when the
 * anomaly clears. Opening an incident is what starts evidence collection.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IncidentService {

    static final String TYPE = "ERROR_SPIKE";

    private final IncidentRepository incidents;
    private final ApplicationEventPublisher events;

    @ApplicationModuleListener
    void onAnomalyConfirmed(AnomalyConfirmed anomalyConfirmed) {
        Instant from = anomalyConfirmed.at().minus(Duration.ofSeconds(Math.max(anomalyConfirmed.windowSeconds(), 60)));
        Optional<Incident> active = incidents.findActive(anomalyConfirmed.applicationId(), anomalyConfirmed.type());
        if (active.isPresent()) {
            boolean wasRecovered = "RECOVERED".equals(active.get().status());
            incidents.touch(active.get().id(), anomalyConfirmed.reason());
            log.info("Anomaly repeated, incident {} reopened/updated", active.get().id());
            if (wasRecovered) {
                events.publishEvent(new IncidentOpened(active.get().id(), anomalyConfirmed.applicationId(),
                        anomalyConfirmed.type(), from, anomalyConfirmed.at()));
            }
            return;
        }
        Incident incident = incidents.insert(anomalyConfirmed.applicationId(), "spring-boot-admin",
                anomalyConfirmed.type(), anomalyConfirmed.reason());
        log.info("Incident {} opened for application {}", incident.id(), anomalyConfirmed.applicationId());
        events.publishEvent(new IncidentOpened(incident.id(), anomalyConfirmed.applicationId(),
                anomalyConfirmed.type(), from, anomalyConfirmed.at()));
    }

    @ApplicationModuleListener
    void onAnomalyCleared(AnomalyCleared anomalyCleared) {
        int changed = incidents.markRecovered(anomalyCleared.applicationId(), anomalyCleared.type());
        if (changed > 0) {
            log.info("Anomaly cleared, {} incident(s) for application {} marked RECOVERED",
                    changed, anomalyCleared.applicationId());
        }
    }
}
