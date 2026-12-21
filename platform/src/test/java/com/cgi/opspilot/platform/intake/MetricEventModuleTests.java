package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ApplicationModuleTest(extraIncludes = {"anomaly", "registry"})
@ActiveProfiles("test")
@Import(MetricEventModuleTests.DatabaseConfiguration.class)
class MetricEventModuleTests {

    @TestConfiguration(proxyBeanMethods = false)
    static class DatabaseConfiguration {

        @Bean
        @ServiceConnection
        PostgreSQLContainer<?> postgres() {
            return new PostgreSQLContainer<>(
                    DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));
        }
    }

    @Autowired
    EventIntakeController intake;

    @Autowired
    ApplicationRepository applications;

    @Autowired
    EnvironmentRepository environments;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void intakePublishesReadingAndAnomalyStoresBaseline(Scenario scenario) {
        ApplicationEntity application = new ApplicationEntity();
        application.setName("metric-event-test-" + UUID.randomUUID());
        application = applications.save(application);
        UUID applicationId = application.getId();

        EnvironmentEntity environment = new EnvironmentEntity();
        environment.setApplicationId(applicationId);
        environment.setName("test");
        environment.setBaseUrl("http://localhost:8082");
        environment = environments.save(environment);
        UUID environmentId = environment.getId();

        Instant at = Instant.parse("2026-01-01T12:00:00Z");
        MetricEventRequest reading = new MetricEventRequest(
                application.getName(), "test", "logback.events", 42.0, at);

        scenario.stimulate(() -> intake.springAdmin(reading))
                .andCleanup(() -> applications.deleteById(applicationId))
                .andWaitAtMost(Duration.ofSeconds(10))
                .andWaitForStateChange(() -> jdbc.query(
                        "SELECT 1 FROM anomaly_state "
                                + "WHERE environment_id = ? AND status = 'NORMAL' AND last_value = ?",
                        rs -> {
                            return rs.next();
                        }, environmentId, reading.value()), Boolean.TRUE::equals)
                .andExpect(MetricEventReceived.class)
                .matching(event -> event.environmentId().equals(environmentId))
                .toArriveAndVerify(event -> {
                    assertThat(event.applicationId()).isEqualTo(applicationId);
                    assertThat(event.metric()).isEqualTo(reading.metric());
                    assertThat(event.value()).isEqualTo(reading.value());
                    assertThat(event.at()).isEqualTo(at);
                });
    }
}
