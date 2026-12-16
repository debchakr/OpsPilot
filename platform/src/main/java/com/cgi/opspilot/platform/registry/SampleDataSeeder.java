package com.cgi.opspilot.platform.registry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Registers the two Step 1 sample apps (running locally on 8082 / 8083) when the registry is empty. */
@Component
@ConditionalOnProperty(name = "opspilot.seed-sample-data", havingValue = "true")
public class SampleDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleDataSeeder.class);

    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;

    public SampleDataSeeder(ApplicationRepository applications, EnvironmentRepository environments) {
        this.applications = applications;
        this.environments = environments;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (applications.count() > 0) {
            return;
        }
        register("orders-service", "Sample orders API", "http://localhost:8082");
        register("payments-service", "Sample payments API", "http://localhost:8083");
        log.info("Seeded sample applications");
    }

    private void register(String name, String description, String baseUrl) {
        ApplicationEntity app = new ApplicationEntity();
        app.setName(name);
        app.setDescription(description);
        app.setOwnerTeam("sample-team");
        app = applications.save(app);

        EnvironmentEntity env = new EnvironmentEntity();
        env.setApplicationId(app.getId());
        env.setName("LOCAL");
        env.setBaseUrl(baseUrl);
        env.setSpringBootAdminName(name);
        environments.save(env);
    }
}
