package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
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
    void on(AnomalyConfirmed a) {
        Instant from = a.at().minus(Duration.ofSeconds(Math.max(a.windowSeconds(), 60)));
        Optional<Incident> active = incidents.findOpenIncidents(a.applicationId(), a.type());
        if (active.isPresent()) {
            boolean wasRecovered = "RECOVERED".equals(active.get().status());
            incidents.touch(active.get().id(), a.reason());
            log.info("Anomaly repeated, incident {} reopened/updated", active.get().id());
            if (wasRecovered) {
                events.publishEvent(new IncidentOpened(active.get().id(), a.applicationId(),
                        a.environmentId(), a.type(), from, a.at()));
            }
            return;
        }
        Incident incident = incidents.insert(a.applicationId(), a.environmentId(), "spring-boot-admin",
                a.type(), a.reason());
        log.info("Incident {} opened for application {}", incident.id(), a.applicationId());
        events.publishEvent(new IncidentOpened(incident.id(), a.applicationId(), a.environmentId(),
                a.type(), from, a.at()));
    }

    @ApplicationModuleListener
    void on(AnomalyCleared c) {
        int changed = incidents.markRecovered(c.applicationId(), c.type());
        if (changed > 0) {
            log.info("Anomaly cleared, {} incident(s) for application {} marked RECOVERED",
                    changed, c.applicationId());
        }
    }
}
