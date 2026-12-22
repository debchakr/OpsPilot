package com.cgi.opspilot.platform.registry;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.context.TestPropertySource;
import com.cgi.opspilot.platform.IntegrationTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The seeder only exists when {@code opspilot.seed-sample-data=true}. It also runs once at start-up, against
 * whatever the shared test database holds at that moment, so these tests empty the tables first (see
 * {@link IntegrationTestBase}) and then call {@code run} themselves to stay independent of test order.
 */
@TestPropertySource(properties = "opspilot.seed-sample-data=true")
class SampleDataSeederIT extends IntegrationTestBase {

    @Autowired
    private SampleDataSeeder seeder;

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private EnvironmentRepository environments;

    @Test
    void seedsTheTwoSampleApplicationsIntoAnEmptyRegistry() {
        seeder.run(new DefaultApplicationArguments());

        assertThat(applications.findAll()).extracting(ApplicationEntity::getName)
                .containsExactlyInAnyOrder("orders-service", "payments-service");

        EnvironmentEntity orders = onlyEnvironmentOf("orders-service");
        assertThat(orders.getName()).isEqualTo("LOCAL");
        assertThat(orders.getBaseUrl()).isEqualTo("http://localhost:8082");
        assertThat(orders.getSpringBootAdminName()).isEqualTo("orders-service");

        EnvironmentEntity payments = onlyEnvironmentOf("payments-service");
        assertThat(payments.getBaseUrl()).isEqualTo("http://localhost:8083");
        assertThat(payments.getSpringBootAdminName()).isEqualTo("payments-service");
    }

    @Test
    void runningTwiceDoesNotDuplicateAnything() {
        seeder.run(new DefaultApplicationArguments());
        seeder.run(new DefaultApplicationArguments());

        assertThat(applications.count()).isEqualTo(2);
        assertThat(environments.count()).isEqualTo(2);
    }

    @Test
    void leavesARegistryThatAlreadyHasDataAlone() {
        ApplicationEntity existing = new ApplicationEntity();
        existing.setName("my-own-app");
        applications.save(existing);

        seeder.run(new DefaultApplicationArguments());

        assertThat(applications.findAll()).extracting(ApplicationEntity::getName).containsExactly("my-own-app");
        assertThat(environments.count()).isZero();
    }

    private EnvironmentEntity onlyEnvironmentOf(String applicationName) {
        ApplicationEntity app = applications.findByName(applicationName).orElseThrow();
        assertThat(environments.findByApplicationId(app.getId())).hasSize(1);
        return environments.findByApplicationId(app.getId()).get(0);
    }
}
