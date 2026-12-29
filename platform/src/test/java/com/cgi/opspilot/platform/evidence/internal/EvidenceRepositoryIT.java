package com.cgi.opspilot.platform.evidence.internal;

import com.cgi.opspilot.platform.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceRepositoryIT extends IntegrationTestBase {

    @Autowired
    private EvidenceRepository evidenceRepository;

    @Test
    void evidenceIsStoredAndRetentionRemovesOnlyExpiredRecords() {
        UUID applicationId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();
        jdbc.update("INSERT INTO applications (id, name) VALUES (?, 'orders')", applicationId);
        jdbc.update("INSERT INTO incidents (id, application_id, source, type, summary) VALUES (?, ?, 'test', 'ERROR_SPIKE', 'test')",
                incidentId, applicationId);
        Instant windowFrom = Instant.parse("2026-01-01T10:00:00Z");
        Instant windowTo = windowFrom.plusSeconds(120);
        evidenceRepository.insert(incidentId, "splunk", "OK", 1, "{\"groups\":[]}", windowFrom, windowTo);
        evidenceRepository.insert(incidentId, "splunk", "FAILED", 0, "{\"error\":\"unavailable\"}", windowFrom, windowTo);
        jdbc.update("UPDATE evidence_records SET collected_at = now() - interval '31 days' WHERE status = 'FAILED'");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM evidence_records WHERE incident_id = ?", Long.class, incidentId))
                .isEqualTo(2);
        assertThat(evidenceRepository.deleteOlderThan(30)).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT * FROM evidence_records WHERE incident_id = ?", incidentId))
                .singleElement().satisfies(evidence ->
                    assertThat(evidence)
                        .containsEntry("incident_id", incidentId)
                        .containsEntry("source", "splunk")
                        .containsEntry("status", "OK")
                        .containsEntry("group_count", 1)
                        .containsEntry("summary", "{\"groups\":[]}")
                        .containsEntry("window_from", Timestamp.from(windowFrom))
                        .containsEntry("window_to", Timestamp.from(windowTo)));
    }
}
