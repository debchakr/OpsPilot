package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.TestcontainersConfiguration;
import com.cgi.opspilot.platform.events.IncidentOpened;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ApplicationModuleTest(extraIncludes = "registry")
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class EvidenceModuleTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void incidentEventTriggersInternalCollectionAndPublishesThePublicEvidenceEvent(Scenario scenario) {
        UUID applicationId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO applications (id, name) VALUES (?, ?)", applicationId, "evidence-test-" + applicationId);
        jdbcTemplate.update("INSERT INTO incidents (id, application_id, source, type, summary) VALUES (?, ?, 'test', 'ERROR_SPIKE', 'test')",
                incidentId, applicationId);
        Instant windowTo = Instant.parse("2026-01-01T10:02:00Z");

        scenario.publish(new IncidentOpened(incidentId, applicationId, "ERROR_SPIKE", windowTo.minusSeconds(120), windowTo))
                .andCleanup(() -> jdbcTemplate.update("DELETE FROM applications WHERE id = ?", applicationId))
                .andWaitAtMost(Duration.ofSeconds(10))
                .andWaitForEventOfType(EvidenceCollected.class)
                .matching(event -> event.incidentId().equals(incidentId))
                .toArriveAndVerify(event -> {
                    assertThat(event).isEqualTo(new EvidenceCollected(incidentId, "splunk", "SKIPPED", 0));
                    assertThat(jdbcTemplate.queryForMap(
                            "SELECT source, status, group_count FROM evidence_records WHERE incident_id = ?", incidentId))
                            .containsEntry("source", "splunk")
                            .containsEntry("status", "SKIPPED")
                            .containsEntry("group_count", 0);
                });
    }
}
