package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The registry's repositories and schema without HTTP in between: Flyway migrations V1 and V4, the JPA mapping
 * (checked by {@code ddl-auto: validate} at start-up), constraints and cascades.
 */
class RegistryPersistenceIT extends IntegrationTestBase {

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private EnvironmentRepository environments;

    @Test
    void anApplicationGetsAnIdAndTheSchemaDefaults() {
        ApplicationEntity saved = applications.saveAndFlush(application("orders"));

        ApplicationEntity reloaded = applications.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("orders");
        assertThat(reloaded.getCriticality()).isEqualTo("MEDIUM");
        assertThat(reloaded.getMonitoring()).isEqualTo("ACTIVE");
        assertThat(reloaded.getCreatedAt()).isNotNull();
    }

    @Test
    void applicationNamesAreUnique() {
        applications.saveAndFlush(application("orders"));

        assertThatThrownBy(() -> applications.saveAndFlush(application("orders")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void existsByNameAndFindByNameMatchTheExactName() {
        applications.save(application("orders"));

        assertThat(applications.existsByName("orders")).isTrue();
        assertThat(applications.existsByName("Orders")).isFalse();
        assertThat(applications.findByName("orders")).isPresent();
        assertThat(applications.findByName("missing")).isEmpty();
    }

    @Test
    void anEnvironmentGetsTheSchemaDefaults() {
        ApplicationEntity app = applications.save(application("orders"));

        EnvironmentEntity saved = environments.saveAndFlush(environment(app.getId(), "DEV", true));

        EnvironmentEntity reloaded = environments.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getHealthPath()).isEqualTo("/actuator/health");
        assertThat(reloaded.getMetricsPath()).isEqualTo("/actuator/prometheus");
        assertThat(reloaded.getDeploymentSource()).isEqualTo(DeploymentSource.NONE);
        assertThat(reloaded.getMetricName()).isEqualTo("logback.events");
        assertThat(reloaded.getMetricTag()).isEqualTo("level:error");
        assertThat(reloaded.getErrorThreshold()).isEqualTo(20);
        assertThat(reloaded.getWindowSeconds()).isEqualTo(300);
        assertThat(reloaded.isEnabled()).isTrue();
        assertThat(reloaded.getCreatedAt()).isNotNull();
    }

    @Test
    void environmentNamesAreUniquePerApplicationOnly() {
        ApplicationEntity orders = applications.save(application("orders"));
        ApplicationEntity payments = applications.save(application("payments"));
        environments.saveAndFlush(environment(orders.getId(), "DEV", true));

        environments.saveAndFlush(environment(payments.getId(), "DEV", true));   // other application: fine
        assertThatThrownBy(() -> environments.saveAndFlush(environment(orders.getId(), "DEV", true)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anEnvironmentMustBelongToAnExistingApplication() {
        assertThatThrownBy(() -> environments.saveAndFlush(environment(UUID.randomUUID(), "DEV", true)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingAnApplicationInTheDatabaseCascadesToItsEnvironments() {
        ApplicationEntity orders = applications.save(application("orders"));
        ApplicationEntity payments = applications.save(application("payments"));
        environments.save(environment(orders.getId(), "DEV", true));
        environments.save(environment(orders.getId(), "PROD", true));
        environments.save(environment(payments.getId(), "DEV", true));

        applications.deleteById(orders.getId());

        assertThat(environments.findByApplicationId(orders.getId())).isEmpty();
        assertThat(environments.findByApplicationId(payments.getId())).hasSize(1);
    }

    @Test
    void findByApplicationIdAndFindByEnabledTrueFilterCorrectly() {
        ApplicationEntity orders = applications.save(application("orders"));
        ApplicationEntity payments = applications.save(application("payments"));
        environments.save(environment(orders.getId(), "DEV", true));
        environments.save(environment(orders.getId(), "OLD", false));
        environments.save(environment(payments.getId(), "DEV", true));

        assertThat(environments.findByApplicationId(orders.getId()))
                .extracting(EnvironmentEntity::getName).containsExactlyInAnyOrder("DEV", "OLD");
        assertThat(environments.findByEnabledTrue())
                .extracting(EnvironmentEntity::getApplicationId)
                .containsExactlyInAnyOrder(orders.getId(), payments.getId());
        assertThat(environments.existsByApplicationIdAndName(orders.getId(), "OLD")).isTrue();
        assertThat(environments.existsByApplicationIdAndName(payments.getId(), "OLD")).isFalse();
    }

    private static ApplicationEntity application(String name) {
        ApplicationEntity app = new ApplicationEntity();
        app.setName(name);
        return app;
    }

    private static EnvironmentEntity environment(UUID applicationId, String name, boolean enabled) {
        EnvironmentEntity env = new EnvironmentEntity();
        env.setApplicationId(applicationId);
        env.setName(name);
        env.setBaseUrl("http://" + name.toLowerCase() + ".example.com");
        env.setEnabled(enabled);
        return env;
    }
}
