package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.OpspilotConstants;
import com.cgi.opspilot.platform.events.AnomalyCleared;
import com.cgi.opspilot.platform.events.AnomalyConfirmed;
import com.cgi.opspilot.platform.events.IncidentOpened;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

/**
 * Opens one incident per application and type when an anomaly is confirmed, and closes it when the
 * anomaly clears. Opening an incident is what starts evidence collection.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IncidentService {

  private final IncidentRepository incidents;
  private final ApplicationEventPublisher events;

  @ApplicationModuleListener
  void on(AnomalyConfirmed anomalyConfirmed) {
    Instant from =
        anomalyConfirmed
            .at()
            .minus(Duration.ofSeconds(Math.max(anomalyConfirmed.windowSeconds(), 60)));
    Optional<Incident> openIncidents =
        incidents.findOpenIncidents(anomalyConfirmed.applicationId(), anomalyConfirmed.type());
    if (openIncidents.isPresent()) {
      boolean wasRecovered =
          OpspilotConstants.INCIDENT_RECOVERED.equals(openIncidents.get().status());
      incidents.touch(openIncidents.get().id(), anomalyConfirmed.reason());
      log.info("Anomaly repeated, incident {} reopened/updated", openIncidents.get().id());
      if (wasRecovered) {
        events.publishEvent(
            new IncidentOpened(
                openIncidents.get().id(),
                anomalyConfirmed.applicationId(),
                anomalyConfirmed.environmentId(),
                anomalyConfirmed.type(),
                from,
                anomalyConfirmed.at()));
      }
      return;
    }

    Incident incident =
        incidents.insert(
            anomalyConfirmed.applicationId(),
            anomalyConfirmed.environmentId(),
            "spring-boot-admin",
            anomalyConfirmed.type(),
            anomalyConfirmed.reason());
    log.info(
        "Incident {} opened for application {}", incident.id(), anomalyConfirmed.applicationId());
    events.publishEvent(
        new IncidentOpened(
            incident.id(),
            anomalyConfirmed.applicationId(),
            anomalyConfirmed.environmentId(),
            anomalyConfirmed.type(),
            from,
            anomalyConfirmed.at()));
  }

  @ApplicationModuleListener
  void on(AnomalyCleared anomalyCleared) {
    int changed =
        incidents.updateIncidentRecovered(anomalyCleared.applicationId(), anomalyCleared.type());
    if (changed > 0) {
      log.info(
          "Anomaly cleared, {} incident(s) for application {} marked RECOVERED",
          changed,
          anomalyCleared.applicationId());
    }
  }
}
