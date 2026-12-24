package com.cgi.opspilot.platform.registry;

<<<<<<< HEAD
=======
import com.cgi.opspilot.platform.IntegrationTestBase;
import com.cgi.opspilot.platform.registry.internal.ApplicationEntity;
import com.cgi.opspilot.platform.registry.internal.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

>>>>>>> main
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cgi.opspilot.platform.IntegrationTestBase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class RegistryPersistenceIT extends IntegrationTestBase {

  @Autowired private ApplicationRepository applications;

<<<<<<< HEAD
  @Test
  void freshInstallCreatesOnlyTheCurrentSchemaInOneMigration() {
    assertThat(
            jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL",
                String.class))
        .containsExactly("1");
    assertThat(
            jdbc.queryForList(
                """
=======
    @Autowired
    private ApplicationLookup applicationLookup;

    @Test
    void publicLookupApiFindsApplicationsByIdAndExactNameAndReportsMissingApplications() {
        ApplicationEntity saved = applications.saveAndFlush(ApplicationEntity.builder()
                .name("orders").enabled(false).errorThreshold(3).windowSeconds(120).build());
        ApplicationDetails expected = new ApplicationDetails(saved.getId(), "orders", false, 3, 120);

        assertThat(applicationLookup.findById(saved.getId())).get()
                .isEqualTo(expected);
        assertThat(applicationLookup.findByName("orders")).get()
                .isEqualTo(expected);
        assertThat(applicationLookup.findById(UUID.randomUUID())).isEmpty();
        assertThat(applicationLookup.findByName("Orders")).isEmpty();
        assertThat(applicationLookup.findByName("missing")).isEmpty();
    }

    @Test
    void freshInstallCreatesOnlyTheCurrentSchemaInOneMigration() {
        assertThat(jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success AND version IS NOT NULL", String.class))
                .containsExactly("1");
        assertThat(jdbc.queryForList("""
>>>>>>> main
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """,
                String.class))
        .containsExactlyInAnyOrder(
            "applications",
            "incidents",
            "anomaly_state",
            "evidence_records",
            "knowledge_documents",
            "knowledge_chunks",
            "investigations",
            "event_publication",
            "flyway_schema_history");
    assertThat(
            jdbc.queryForList(
                """
                SELECT column_name FROM information_schema.columns
                WHERE table_schema = current_schema()
                """,
                String.class))
        .doesNotContain(
            "environment_id",
            "runbook_url",
            "notification_targets",
            "monitoring",
            "base_url",
            "health_path",
            "metrics_path",
            "deployment_source",
            "secret_ref",
            "log_search",
            "spring_boot_admin_name",
            "metric_name",
            "metric_tag");
  }

  @Test
  void databaseDefaultsEnableMonitoringForNewApplications() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO applications (id, name, git_url) VALUES (?, 'orders', 'git@github.com:acme/orders.git')",
        id);

    assertThat(jdbc.queryForMap("SELECT * FROM applications WHERE id = ?", id))
        .containsEntry("git_url", "git@github.com:acme/orders.git")
        .containsEntry("criticality", "MEDIUM")
        .containsEntry("enabled", true)
        .containsEntry("error_threshold", 20)
        .containsEntry("window_seconds", 300);
  }

  @Test
  void anApplicationGetsAnIdAndTheSchemaDefaults() {
    ApplicationEntity saved = applications.saveAndFlush(application("orders"));

    ApplicationEntity reloaded = applications.findById(saved.getId()).orElseThrow();
    assertThat(reloaded.getName()).isEqualTo("orders");
    assertThat(reloaded.getCriticality()).isEqualTo("MEDIUM");
    assertThat(reloaded.getCreatedAt()).isNotNull();
    assertThat(reloaded.getErrorThreshold()).isEqualTo(20);
    assertThat(reloaded.getWindowSeconds()).isEqualTo(300);
    assertThat(reloaded.isEnabled()).isTrue();
  }

  @Test
  void applicationNamesAreUnique() {
    applications.saveAndFlush(application("orders"));

    assertThatThrownBy(() -> applications.saveAndFlush(application("orders")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void findByNameMatchesTheExactName() {
    applications.save(application("orders"));

    assertThat(applications.findByName("Orders")).isEmpty();
    assertThat(applications.findByName("orders")).isPresent();
    assertThat(applications.findByName("missing")).isEmpty();
  }

  @Test
  void deletingAnApplicationCascadesToItsAnomalyStateAndIncidents() {
    ApplicationEntity orders = applications.save(application("orders"));
    ApplicationEntity payments = applications.save(application("payments"));
    jdbc.update(
        "INSERT INTO anomaly_state (application_id) VALUES (?), (?)",
        orders.getId(),
        payments.getId());
    jdbc.update(
        "INSERT INTO incidents (id, application_id, source, type, summary) VALUES (?, ?, 'test', 'ERROR_SPIKE', 'test')",
        UUID.randomUUID(),
        orders.getId());

    applications.deleteById(orders.getId());

    assertThat(jdbc.queryForList("SELECT application_id FROM anomaly_state", UUID.class))
        .containsExactly(payments.getId());
    assertThat(jdbc.queryForObject("SELECT count(*) FROM incidents", Long.class)).isZero();
  }

  private static ApplicationEntity application(String name) {
    return ApplicationEntity.builder().name(name).build();
  }
}
