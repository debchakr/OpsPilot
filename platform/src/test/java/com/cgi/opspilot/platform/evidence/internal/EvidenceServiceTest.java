package com.cgi.opspilot.platform.evidence.internal;

import com.cgi.opspilot.platform.evidence.EvidenceCollected;
import com.cgi.opspilot.platform.events.IncidentOpened;
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessResourceFailureException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {

    @Mock private ApplicationLookup applicationLookup;
    @Mock private SplunkEvidenceClient splunkEvidenceClient;
    @Mock private EvidenceRepository evidenceRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UUID applicationId = UUID.randomUUID();
    private final ApplicationDetails application = new ApplicationDetails(applicationId, "orders", true, 3, 120);
    private final IncidentOpened incidentOpened = new IncidentOpened(UUID.randomUUID(), applicationId, "ERROR_SPIKE",
            Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-01T10:02:00Z"));
    private EvidenceService evidenceService;

    @BeforeEach
    void setUp() {
        evidenceService = createService(objectMapper);
    }

    @Test
    void collectedEvidenceIsStoredBeforeItsPublicEventIsPublished() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        List<ErrorGroup> errorGroups = List.of(new ErrorGroup("orders", "failed", 3, "", "", "sample"));
        when(splunkEvidenceClient.isEnabled()).thenReturn(true);
        when(splunkEvidenceClient.findErrorGroups(application, incidentOpened.windowFrom(), incidentOpened.windowTo()))
                .thenReturn(errorGroups);

        evidenceService.onIncidentOpened(incidentOpened);

        var publicationOrder = inOrder(evidenceRepository, eventPublisher);
        publicationOrder.verify(evidenceRepository).insert(incidentOpened.incidentId(), "splunk", "OK", 1,
                objectMapper.writeValueAsString(java.util.Map.of("groups", errorGroups)),
                incidentOpened.windowFrom(), incidentOpened.windowTo());
        publicationOrder.verify(eventPublisher).publishEvent(new EvidenceCollected(incidentOpened.incidentId(), "splunk", "OK", 1));
    }

    @Test
    void disabledSplunkStoresSkippedEvidenceWithoutSearching() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        evidenceService.onIncidentOpened(incidentOpened);

        assertStoredFailureSummary("SKIPPED", "Splunk is disabled (opspilot.splunk.enabled=false)");
        verify(eventPublisher).publishEvent(new EvidenceCollected(incidentOpened.incidentId(), "splunk", "SKIPPED", 0));
    }

    @Test
    void splunkFailureStoresFailedEvidenceAndPublishesItsStatus() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        when(splunkEvidenceClient.isEnabled()).thenReturn(true);
        when(splunkEvidenceClient.findErrorGroups(application, incidentOpened.windowFrom(), incidentOpened.windowTo()))
                .thenThrow(new SplunkEvidenceException("Splunk returned HTTP 503"));

        evidenceService.onIncidentOpened(incidentOpened);

        assertStoredFailureSummary("FAILED", "Splunk returned HTTP 503");
        verify(eventPublisher).publishEvent(new EvidenceCollected(incidentOpened.incidentId(), "splunk", "FAILED", 0));
    }

    @Test
    void storageFailurePropagatesWithoutPublishingOrRecordingASourceFailure() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        when(splunkEvidenceClient.isEnabled()).thenReturn(true);
        when(splunkEvidenceClient.findErrorGroups(application, incidentOpened.windowFrom(), incidentOpened.windowTo()))
                .thenReturn(List.of());
        var storageFailure = new DataAccessResourceFailureException("Database unavailable");
        doThrow(storageFailure).when(evidenceRepository).insert(eq(incidentOpened.incidentId()), eq("splunk"),
                eq("OK"), eq(0), anyString(), eq(incidentOpened.windowFrom()), eq(incidentOpened.windowTo()));

        assertThatThrownBy(() -> evidenceService.onIncidentOpened(incidentOpened)).isSameAs(storageFailure);

        verifyNoInteractions(eventPublisher);
        verify(evidenceRepository).insert(incidentOpened.incidentId(), "splunk", "OK", 0, "{\"groups\":[]}",
                incidentOpened.windowFrom(), incidentOpened.windowTo());
    }

    @Test
    void serializationFailurePropagatesWithoutStoringAnEmptySummary() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.of(application));
        ObjectMapper failingObjectMapper = mock(ObjectMapper.class);
        JacksonException serializationFailure = mock(JacksonException.class);
        when(failingObjectMapper.writeValueAsString(any())).thenThrow(serializationFailure);

        assertThatThrownBy(() -> createService(failingObjectMapper).onIncidentOpened(incidentOpened))
                .isSameAs(serializationFailure);

        verifyNoInteractions(evidenceRepository, eventPublisher);
    }

    @Test
    void missingApplicationDoesNotCollectOrStoreEvidence() {
        when(applicationLookup.findById(applicationId)).thenReturn(Optional.empty());

        evidenceService.onIncidentOpened(incidentOpened);

        verifyNoInteractions(splunkEvidenceClient, evidenceRepository, eventPublisher);
    }

    @Test
    void cleanupUsesTheConfiguredRetentionPeriod() {
        evidenceService.deleteExpiredEvidence();

        verify(evidenceRepository).deleteOlderThan(30);
    }

    private EvidenceService createService(ObjectMapper summaryObjectMapper) {
        return new EvidenceService(applicationLookup, splunkEvidenceClient, evidenceRepository,
                summaryObjectMapper, eventPublisher, 30);
    }

    private void assertStoredFailureSummary(String status, String errorMessage) {
        ArgumentCaptor<String> summary = ArgumentCaptor.forClass(String.class);
        verify(evidenceRepository).insert(eq(incidentOpened.incidentId()), eq("splunk"), eq(status), eq(0),
                summary.capture(), eq(incidentOpened.windowFrom()), eq(incidentOpened.windowTo()));
        assertThat(objectMapper.readTree(summary.getValue()).get("error").asString()).isEqualTo(errorMessage);
        assertThat(objectMapper.readTree(summary.getValue()).get("groups").isEmpty()).isTrue();
    }
}
