package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.OpspilotConstants;
import com.cgi.opspilot.platform.events.EvidenceCollected;
import com.cgi.opspilot.platform.events.IncidentOpened;
<<<<<<< HEAD
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import java.util.List;
=======
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
>>>>>>> main
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Reads evidence only after an incident is opened, stores a masked summary, then announces it. A
 * failing source never fails the incident: the failure is recorded as evidence with status FAILED.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EvidenceService {

  public static final String SPLUNK = "splunk";

<<<<<<< HEAD
  private final ApplicationRepository applicationRepository;
  private final SplunkEvidenceClient splunkEvidenceClient;
  private final EvidenceRepository evidenceRepository;
  private final ObjectMapper mapper;
  private final ApplicationEventPublisher eventPublisher;

  @Value("${opspilot.retention-days:30}")
  private final int retentionDays;

  @ApplicationModuleListener
  void onIncidentOpened(IncidentOpened incident) {
    ApplicationEntity app = applicationRepository.findById(incident.applicationId()).orElse(null);
    if (app == null) {
      log.warn("Incident {}: application no longer exists", incident.incidentId());
      return;
=======
    private final ApplicationLookup applications;
    private final SplunkEvidenceClient splunk;
    private final EvidenceRepository repository;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher events;
    @Value("${opspilot.retention-days:30}")
    private final int retentionDays;

    @ApplicationModuleListener
    void on(IncidentOpened incident) {
        ApplicationDetails app = applications.findById(incident.applicationId()).orElse(null);
        if (app == null) {
            log.warn("Incident {}: application no longer exists", incident.incidentId());
            return;
        }
        if (!splunk.enabled()) {
            record(incident, SPLUNK, "SKIPPED", List.of(), "Splunk is disabled (opspilot.splunk.enabled=false)");
            return;
        }
        try {
            List<ErrorGroup> groups = splunk.errorGroups(app, incident.windowFrom(), incident.windowTo());
            record(incident, SPLUNK, "OK", groups, null);
            log.info("Incident {}: {} error group(s) stored from Splunk", incident.incidentId(), groups.size());
        } catch (Exception e) {
            log.warn("Incident {}: Splunk evidence failed: {}", incident.incidentId(), e.getMessage());
            record(incident, SPLUNK, "FAILED", List.of(), e.getMessage());
        }
>>>>>>> main
    }
    if (!splunkEvidenceClient.enabled()) {
      recordEvidence(
          incident,
          SPLUNK,
          OpspilotConstants.EVIDENCE_STATUS_SKIPPED,
          List.of(),
          "Splunk is disabled (opspilot.splunk.enabled=false)");
      return;
    }
    try {
      List<ErrorGroup> groups = splunkEvidenceClient.errorGroups(app, incident.windowFrom(), incident.windowTo());
      recordEvidence(incident, SPLUNK, OpspilotConstants.EVIDENCE_STATUS_OK, groups, null);
      log.info(
          "Incident {}: {} error group(s) stored from Splunk",
          incident.incidentId(),
          groups.size());
    } catch (Exception e) {
      log.warn("Incident {}: Splunk evidence failed: {}", incident.incidentId(), e.getMessage());
      recordEvidence(
          incident, SPLUNK, OpspilotConstants.EVIDENCE_STATUS_FAILED, List.of(), e.getMessage());
    }
  }

  private void recordEvidence(
      IncidentOpened incident,
      String source,
      String status,
      List<ErrorGroup> groups,
      String error) {
    String summary;
    try {
      summary =
          mapper.writeValueAsString(
              error == null
                  ? java.util.Map.of("groups", groups)
                  : java.util.Map.of("groups", groups, "error", error));
    } catch (JacksonException e) {
      summary = "{}";
    }
    evidenceRepository.insert(
        incident.incidentId(),
        source,
        status,
        groups.size(),
        summary,
        incident.windowFrom(),
        incident.windowTo());
    eventPublisher.publishEvent(
        new EvidenceCollected(incident.incidentId(), source, status, groups.size()));
  }

  /** Evidence is a summary kept for a limited time only. */
  @Scheduled(initialDelay = 60_000, fixedDelay = 86_400_000)
  void cleanup() {
    int deleted = evidenceRepository.deleteOlderThan(retentionDays);
    if (deleted > 0) {
      log.info("Deleted {} evidence record(s) older than {} days", deleted, retentionDays);
    }
  }
}
