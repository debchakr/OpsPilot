package com.cgi.opspilot.platform.intake;

import static org.assertj.core.api.Assertions.assertThat;

import com.cgi.opspilot.platform.TestcontainersConfiguration;
<<<<<<< HEAD
import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
=======
>>>>>>> main
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;

@ApplicationModuleTest(extraIncludes = {"anomaly", "registry"})
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MetricEventModuleTests {

  @Autowired EventIntakeController intake;

<<<<<<< HEAD
  @Autowired ApplicationRepository applications;

  @Autowired JdbcTemplate jdbc;

  @Test
  void intakePublishesReadingAndAnomalyStoresBaseline(Scenario scenario) {
    ApplicationEntity application =
        applications.save(
            ApplicationEntity.builder().name("metric-event-test-" + UUID.randomUUID()).build());
    UUID applicationId = application.getId();

    Instant at = Instant.parse("2026-01-01T12:00:00Z");
    MetricEventRequest reading =
        new MetricEventRequest(application.getName(), "logback.events", 42.0, at);

    scenario
        .stimulate(() -> intake.springAdmin(reading))
        .andCleanup(() -> applications.deleteById(applicationId))
        .andWaitAtMost(Duration.ofSeconds(10))
        .andWaitForStateChange(
            () ->
                jdbc.query(
                    "SELECT 1 FROM anomaly_state "
                        + "WHERE application_id = ? AND status = 'NORMAL' AND last_value = ?",
                    rs -> {
                      return rs.next();
                    },
                    applicationId,
                    reading.value()),
            Boolean.TRUE::equals)
        .andExpect(MetricEventReceived.class)
        .matching(event -> event.applicationId().equals(applicationId))
        .toArriveAndVerify(
            event -> {
              assertThat(event.applicationId()).isEqualTo(applicationId);
              assertThat(event.metric()).isEqualTo(reading.metric());
              assertThat(event.value()).isEqualTo(reading.value());
              assertThat(event.at()).isEqualTo(at);
            });
  }
=======
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void intakePublishesReadingAndAnomalyStoresBaseline(Scenario scenario) {
        UUID applicationId = UUID.randomUUID();
        String applicationName = "metric-event-test-" + applicationId;
        jdbc.update("INSERT INTO applications (id, name) VALUES (?, ?)", applicationId, applicationName);

        Instant at = Instant.parse("2026-01-01T12:00:00Z");
        MetricEventRequest reading = new MetricEventRequest(
                applicationName, "logback.events", 42.0, at);

        scenario.stimulate(() -> intake.springAdmin(reading))
                .andCleanup(() -> jdbc.update("DELETE FROM applications WHERE id = ?", applicationId))
                .andWaitAtMost(Duration.ofSeconds(10))
                .andWaitForStateChange(() -> jdbc.query(
                        "SELECT 1 FROM anomaly_state "
                                + "WHERE application_id = ? AND status = 'NORMAL' AND last_value = ?",
                        rs -> {
                            return rs.next();
                        }, applicationId, reading.value()), Boolean.TRUE::equals)
                .andExpect(MetricEventReceived.class)
                .matching(event -> event.applicationId().equals(applicationId))
                .toArriveAndVerify(event -> {
                    assertThat(event.applicationId()).isEqualTo(applicationId);
                    assertThat(event.metric()).isEqualTo(reading.metric());
                    assertThat(event.value()).isEqualTo(reading.value());
                    assertThat(event.at()).isEqualTo(at);
                });
    }
>>>>>>> main
}
