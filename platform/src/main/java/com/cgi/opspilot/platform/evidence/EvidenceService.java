package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.events.EvidenceCollected;
import com.cgi.opspilot.platform.events.IncidentOpened;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Reads evidence only after an incident is opened, stores a masked summary, then announces it.
 * A failing source never fails the incident: the failure is recorded as evidence with status FAILED.
 */
@Service
public class EvidenceService {

    private static final Logger log = LoggerFactory.getLogger(EvidenceService.class);
    public static final String SPLUNK = "splunk";

    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;
    private final SplunkEvidenceClient splunk;
    private final EvidenceRepository repository;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher events;
    private final int retentionDays;

    public EvidenceService(ApplicationRepository applications, EnvironmentRepository environments,
                           SplunkEvidenceClient splunk, EvidenceRepository repository, ObjectMapper mapper,
                           ApplicationEventPublisher events,
                           @Value("${opspilot.retention-days:30}") int retentionDays) {
        this.applications = applications;
        this.environments = environments;
        this.splunk = splunk;
        this.repository = repository;
        this.mapper = mapper;
        this.events = events;
        this.retentionDays = retentionDays;
    }

    @ApplicationModuleListener
    void on(IncidentOpened incident) {
        ApplicationEntity app = applications.findById(incident.applicationId()).orElse(null);
        EnvironmentEntity env = environments.findById(incident.environmentId()).orElse(null);
        if (app == null || env == null) {
            log.warn("Incident {}: application or environment no longer exists", incident.incidentId());
            return;
        }
        if (!splunk.enabled()) {
            record(incident, SPLUNK, "SKIPPED", List.of(), "Splunk is disabled (opspilot.splunk.enabled=false)");
            return;
        }
        try {
            List<ErrorGroup> groups = splunk.errorGroups(app, env, incident.windowFrom(), incident.windowTo());
            record(incident, SPLUNK, "OK", groups, null);
            log.info("Incident {}: {} error group(s) stored from Splunk", incident.incidentId(), groups.size());
        } catch (Exception e) {
            log.warn("Incident {}: Splunk evidence failed: {}", incident.incidentId(), e.getMessage());
            record(incident, SPLUNK, "FAILED", List.of(), e.getMessage());
        }
    }

    private void record(IncidentOpened incident, String source, String status, List<ErrorGroup> groups, String error) {
        String summary;
        try {
            summary = mapper.writeValueAsString(error == null
                    ? java.util.Map.of("groups", groups)
                    : java.util.Map.of("groups", groups, "error", error));
        } catch (JacksonException e) {
            summary = "{}";
        }
        repository.insert(incident.incidentId(), source, status, groups.size(), summary,
                incident.windowFrom(), incident.windowTo());
        events.publishEvent(new EvidenceCollected(incident.incidentId(), source, status, groups.size()));
    }

    /** Evidence is a summary kept for a limited time only. */
    @Scheduled(initialDelay = 60_000, fixedDelay = 86_400_000)
    void cleanup() {
        int deleted = repository.deleteOlderThan(retentionDays);
        if (deleted > 0) {
            log.info("Deleted {} evidence record(s) older than {} days", deleted, retentionDays);
        }
    }
}
