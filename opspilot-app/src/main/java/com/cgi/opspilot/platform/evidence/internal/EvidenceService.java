package com.cgi.opspilot.platform.evidence.internal;

import com.cgi.opspilot.platform.evidence.EvidenceCollected;
import com.cgi.opspilot.platform.events.IncidentOpened;
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class EvidenceService {

    private static final String SPLUNK_SOURCE = "splunk";
    private static final String COLLECTED_STATUS = "OK";
    private static final String SKIPPED_STATUS = "SKIPPED";
    private static final String FAILED_STATUS = "FAILED";

    private final ApplicationLookup applicationLookup;
    private final SplunkEvidenceClient splunkEvidenceClient;
    private final EvidenceRepository evidenceRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    @Value("${opspilot.retention-days:30}")
    private final int retentionDays;

    @ApplicationModuleListener
    void onIncidentOpened(IncidentOpened incidentOpened) {
        ApplicationDetails application = applicationLookup.findById(incidentOpened.applicationId()).orElse(null);
        if (application == null) {
            log.warn("Incident {}: application no longer exists", incidentOpened.incidentId());
            return;
        }
        if (!splunkEvidenceClient.isEnabled()) {
            storeEvidenceAndPublish(incidentOpened, SKIPPED_STATUS, List.of(),
                    "Splunk is disabled (opspilot.splunk.enabled=false)");
            return;
        }

        List<ErrorGroup> errorGroups;
        try {
            errorGroups = splunkEvidenceClient.findErrorGroups(application, incidentOpened.windowFrom(), incidentOpened.windowTo());
        } catch (SplunkEvidenceException exception) {
            log.warn("Incident {}: Splunk evidence failed: {}", incidentOpened.incidentId(), exception.getMessage());
            storeEvidenceAndPublish(incidentOpened, FAILED_STATUS, List.of(), exception.getMessage());
            return;
        }

        storeEvidenceAndPublish(incidentOpened, COLLECTED_STATUS, errorGroups, null);
        log.info("Incident {}: {} error group(s) stored from Splunk", incidentOpened.incidentId(), errorGroups.size());
    }

    private void storeEvidenceAndPublish(IncidentOpened incidentOpened, String status,
                                         List<ErrorGroup> errorGroups, String errorMessage) {
        String summary = serializeSummary(errorGroups, errorMessage);
        evidenceRepository.insert(incidentOpened.incidentId(), SPLUNK_SOURCE, status, errorGroups.size(), summary,
                incidentOpened.windowFrom(), incidentOpened.windowTo());
        eventPublisher.publishEvent(new EvidenceCollected(incidentOpened.incidentId(), SPLUNK_SOURCE, status, errorGroups.size()));
    }

    private String serializeSummary(List<ErrorGroup> errorGroups, String errorMessage) {
        Map<String, Object> summary = errorMessage == null
                ? Map.of("groups", errorGroups)
                : Map.of("groups", errorGroups, "error", errorMessage);
        return objectMapper.writeValueAsString(summary);
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 86_400_000)
    void deleteExpiredEvidence() {
        int deletedRecordCount = evidenceRepository.deleteOlderThan(retentionDays);
        if (deletedRecordCount > 0) {
            log.info("Deleted {} evidence record(s) older than {} days", deletedRecordCount, retentionDays);
        }
    }
}
