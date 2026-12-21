package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.IntegrationTestBase;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Shared repositories and "set the scene through the API" helpers for the registry tests. */
abstract class AbstractRegistryIT extends IntegrationTestBase {

    @Autowired
    protected ApplicationRepository applications;

    @Autowired
    protected EnvironmentRepository environments;

    /** Creates an application through the API and returns its id. */
    protected String createApplication(String name) throws Exception {
        return json(postJson("/api/applications", RegistryJson.app(name)).andExpect(status().isCreated()), "$.id");
    }

    /** Adds an environment through the API and returns its id. */
    protected String createEnvironment(String appId, String name, String baseUrl) throws Exception {
        return json(postJson("/api/applications/" + appId + "/environments", RegistryJson.env(name, baseUrl))
                .andExpect(status().isCreated()), "$.id");
    }

    /** Registers an application with environments through the API and returns the application id. */
    protected String register(String registrationJson) throws Exception {
        return json(postJson("/api/registrations", registrationJson).andExpect(status().isCreated()),
                "$.application.id");
    }

    protected EnvironmentEntity environmentOf(String appId, String envName) {
        return environments.findByApplicationId(UUID.fromString(appId)).stream()
                .filter(e -> e.getName().equals(envName))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No environment " + envName + " for application " + appId));
    }
}
