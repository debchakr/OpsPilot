package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.events.ApplicationRegistered;
import com.cgi.opspilot.platform.events.ApplicationUpdated;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * /api/registrations (register, validate, read, update) and PATCH /api/applications/{id}/status:
 * the whole self-registration flow against the real database, including the events other modules react to.
 */
class RegistrationApiIT extends AbstractRegistryIT {

    @Autowired
    private RegistrationService service;

    private static String richDevEnvironment() {
        return """
                {"name":"DEV","baseUrl":"http://dev.example.com/","healthPath":"/health","metricsPath":"/metrics",
                 "springBootAdminName":"orders-dev","metricName":"http.server.errors","metricTag":"status:5xx",
                 "errorThreshold":3,"windowSeconds":120,"logSearch":"index=main app=orders",
                 "deploymentSource":"CLOUD_FOUNDRY","secretRef":"vault:orders-dev"}""";
    }

    // ---- register -----------------------------------------------------------------------------

    @Test
    void registerSavesTheApplicationAndAllItsEnvironments() throws Exception {
        var result = postJson("/api/registrations", RegistryJson.registration("orders",
                richDevEnvironment(),
                RegistryJson.env("PROD", "https://orders.example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.application.id").isNotEmpty())
                .andExpect(jsonPath("$.application.name").value("orders"))
                .andExpect(jsonPath("$.application.criticality").value("HIGH"))
                .andExpect(jsonPath("$.application.monitoring").value("ACTIVE"))
                .andExpect(jsonPath("$.application.notificationTargets").value("a@example.com,b@example.com"))
                .andExpect(jsonPath("$.environments.length()").value(2));
        UUID appId = UUID.fromString(json(result, "$.application.id"));

        ApplicationEntity app = applications.findById(appId).orElseThrow();
        assertThat(app.getOwnerTeam()).isEqualTo("payments");
        assertThat(app.getNotificationTargets()).isEqualTo("a@example.com,b@example.com");

        EnvironmentEntity dev = environmentOf(appId.toString(), "DEV");
        assertThat(dev.getBaseUrl()).isEqualTo("http://dev.example.com");          // trailing slash stripped
        assertThat(dev.getHealthPath()).isEqualTo("/health");
        assertThat(dev.getMetricsPath()).isEqualTo("/metrics");
        assertThat(dev.getSpringBootAdminName()).isEqualTo("orders-dev");
        assertThat(dev.getMetricName()).isEqualTo("http.server.errors");
        assertThat(dev.getMetricTag()).isEqualTo("status:5xx");
        assertThat(dev.getErrorThreshold()).isEqualTo(3);
        assertThat(dev.getWindowSeconds()).isEqualTo(120);
        assertThat(dev.getLogSearch()).isEqualTo("index=main app=orders");
        assertThat(dev.getDeploymentSource()).isEqualTo(DeploymentSource.CLOUD_FOUNDRY);
        assertThat(dev.getSecretRef()).isEqualTo("vault:orders-dev");

        EnvironmentEntity prod = environmentOf(appId.toString(), "PROD");
        assertThat(prod.getApplicationId()).isEqualTo(appId);
        assertThat(prod.getHealthPath()).isEqualTo("/actuator/health");
        assertThat(prod.getMetricsPath()).isEqualTo("/actuator/prometheus");
        assertThat(prod.getMetricName()).isEqualTo("logback.events");
        assertThat(prod.getMetricTag()).isEqualTo("level:error");
        assertThat(prod.getErrorThreshold()).isEqualTo(20);
        assertThat(prod.getWindowSeconds()).isEqualTo(300);
        assertThat(prod.getDeploymentSource()).isEqualTo(DeploymentSource.NONE);
        assertThat(prod.isEnabled()).isTrue();
    }

    @Test
    void registerWithoutOptionalApplicationFieldsUsesDefaults() throws Exception {
        postJson("/api/registrations", RegistryJson.registrationRaw("{\"name\":\"orders\"}",
                RegistryJson.env("DEV", "http://dev.example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.application.criticality").value("MEDIUM"))
                .andExpect(jsonPath("$.application.monitoring").value("ACTIVE"))
                .andExpect(jsonPath("$.application.notificationTargets").doesNotExist());
    }

    @Test
    void registerPublishesApplicationRegisteredOnce() throws Exception {
        UUID appId = UUID.fromString(register(RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com"))));

        assertThat(events.stream(ApplicationRegistered.class).toList())
                .containsExactly(new ApplicationRegistered(appId, "orders"));
        assertThat(events.stream(ApplicationUpdated.class)).isEmpty();
    }

    @Test
    void registerWithAnExistingApplicationNameIsAConflictAndChangesNothing() throws Exception {
        register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        postJson("/api/registrations", RegistryJson.registration("orders",
                RegistryJson.env("QA", "http://qa.example.com")))
                .andExpect(status().isConflict());

        assertThat(applications.count()).isEqualTo(1);
        assertThat(environments.findAll()).extracting(EnvironmentEntity::getName).containsExactly("DEV");
        assertThat(events.stream(ApplicationRegistered.class)).hasSize(1);   // only the first registration
    }

    @Test
    void registerWithDuplicateEnvironmentNamesIsABadRequestAndSavesNothing() throws Exception {
        postJson("/api/registrations", RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://a.example.com"),
                RegistryJson.env("DEV", "http://b.example.com")))
                .andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
        assertThat(environments.count()).isZero();
        assertThat(events.stream(ApplicationRegistered.class)).isEmpty();
    }

    static Stream<Arguments> invalidRegistrations() {
        String env = RegistryJson.env("DEV", "http://dev.example.com");
        return Stream.of(
                Arguments.of("application missing", "{\"environments\":[" + env + "]}"),
                Arguments.of("environments missing", "{\"application\":{\"name\":\"orders\"}}"),
                Arguments.of("environments empty", RegistryJson.registrationRaw("{\"name\":\"orders\"}")),
                Arguments.of("application name blank", RegistryJson.registrationRaw("{\"name\":\"\"}", env)),
                Arguments.of("application name over 100 chars",
                        RegistryJson.registrationRaw("{\"name\":\"" + "n".repeat(101) + "\"}", env)),
                Arguments.of("criticality not in LOW|MEDIUM|HIGH|CRITICAL",
                        RegistryJson.registrationRaw("{\"name\":\"orders\",\"criticality\":\"URGENT\"}", env)),
                Arguments.of("environment name blank",
                        RegistryJson.registrationRaw("{\"name\":\"orders\"}", RegistryJson.env("", "http://dev.example.com"))),
                Arguments.of("environment baseUrl not http(s)",
                        RegistryJson.registrationRaw("{\"name\":\"orders\"}", RegistryJson.env("DEV", "dev.example.com"))),
                Arguments.of("environment name over 50 chars",
                        RegistryJson.registrationRaw("{\"name\":\"orders\"}", RegistryJson.env("n".repeat(51), "http://dev.example.com"))),
                Arguments.of("springBootAdminName over 100 chars", RegistryJson.registrationRaw("{\"name\":\"orders\"}",
                        "{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"springBootAdminName\":\"" + "s".repeat(101) + "\"}")),
                Arguments.of("unknown deploymentSource", RegistryJson.registrationRaw("{\"name\":\"orders\"}",
                        "{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"deploymentSource\":\"JENKINS\"}")));
    }

    @ParameterizedTest(name = "register rejects: {0}")
    @MethodSource("invalidRegistrations")
    void registerRejectsAnInvalidRequest(String label, String body) throws Exception {
        postJson("/api/registrations", body).andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
        assertThat(environments.count()).isZero();
        assertThat(events.stream(ApplicationRegistered.class)).isEmpty();
    }

    @Test
    void registerIsAllOrNothingWhenTheDatabaseRejectsAnEnvironment() {
        // healthPath has no bean-validation limit, but the column is VARCHAR(200): the INSERT fails at commit.
        var tooLongPath = "/" + "p".repeat(250);
        var request = new RegistrationRequest(
                new RegistrationRequest.AppPart("atomic-app", null, null, null, null, null),
                List.of(new RegistrationRequest.EnvPart("DEV", "http://dev.example.com", tooLongPath,
                        null, null, null, null, null, null, null, null, null)));

        assertThatThrownBy(() -> service.register(request))
                .isInstanceOfAny(DataAccessException.class, TransactionException.class);

        assertThat(applications.existsByName("atomic-app")).isFalse();   // the application insert was rolled back too
        assertThat(environments.count()).isZero();
        // Not asserted: the event. register() publishes it before the commit, so a plain listener would still see it;
        // @ApplicationModuleListener (after commit) would not.
    }

    // ---- read ---------------------------------------------------------------------------------

    @Test
    void getReturnsTheApplicationWithItsEnvironments() throws Exception {
        String appId = register(RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com"),
                RegistryJson.env("PROD", "https://orders.example.com")));

        var result = getJson("/api/registrations/" + appId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.id").value(appId))
                .andExpect(jsonPath("$.application.name").value("orders"));
        List<String> names = json(result, "$.environments[*].name");
        assertThat(names).containsExactlyInAnyOrder("DEV", "PROD");
    }

    @Test
    void getOfAnUnknownApplicationIsNotFound() throws Exception {
        getJson("/api/registrations/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }

    // ---- update -------------------------------------------------------------------------------

    @Test
    void updateMatchesEnvironmentsByNameAddsNewOnesAndRemovesTheRest() throws Exception {
        String appId = register(RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com", 5),
                RegistryJson.env("PROD", "https://orders.example.com")));
        UUID devIdBefore = environmentOf(appId, "DEV").getId();

        var result = putJson("/api/registrations/" + appId, RegistryJson.registrationRaw(
                "{\"name\":\"orders\",\"description\":\"changed\",\"criticality\":\"LOW\"}",
                "{\"name\":\"DEV\",\"baseUrl\":\"http://dev2.example.com/\",\"errorThreshold\":3,\"windowSeconds\":120}",
                RegistryJson.env("STAGING", "http://staging.example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.description").value("changed"))
                .andExpect(jsonPath("$.application.criticality").value("LOW"))
                .andExpect(jsonPath("$.environments.length()").value(2));
        List<String> names = json(result, "$.environments[*].name");
        assertThat(names).containsExactlyInAnyOrder("DEV", "STAGING");

        List<EnvironmentEntity> stored = environments.findByApplicationId(UUID.fromString(appId));
        assertThat(stored).extracting(EnvironmentEntity::getName).containsExactlyInAnyOrder("DEV", "STAGING");
        EnvironmentEntity dev = environmentOf(appId, "DEV");
        assertThat(dev.getId()).isEqualTo(devIdBefore);                       // updated in place, not recreated
        assertThat(dev.getBaseUrl()).isEqualTo("http://dev2.example.com");
        assertThat(dev.getErrorThreshold()).isEqualTo(3);
        assertThat(dev.getWindowSeconds()).isEqualTo(120);

        ApplicationEntity app = applications.findById(UUID.fromString(appId)).orElseThrow();
        assertThat(app.getDescription()).isEqualTo("changed");
        assertThat(app.getCriticality()).isEqualTo("LOW");
    }

    @Test
    void updatePublishesApplicationUpdated() throws Exception {
        String appId = register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        putJson("/api/registrations/" + appId, RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com")))
                .andExpect(status().isOk());

        assertThat(events.stream(ApplicationUpdated.class).toList())
                .containsExactly(new ApplicationUpdated(UUID.fromString(appId), "orders"));
    }

    @Test
    void updateCanRenameTheApplication() throws Exception {
        String appId = register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        putJson("/api/registrations/" + appId, RegistryJson.registration("orders-v2",
                RegistryJson.env("DEV", "http://dev.example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.name").value("orders-v2"));

        assertThat(applications.existsByName("orders")).isFalse();
        assertThat(applications.existsByName("orders-v2")).isTrue();
    }

    @Test
    void updateRenamingOntoAnotherApplicationIsAConflictAndChangesNothing() throws Exception {
        register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));
        String paymentsId = register(RegistryJson.registration("payments", RegistryJson.env("DEV", "http://pay.example.com")));

        putJson("/api/registrations/" + paymentsId, RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://changed.example.com")))
                .andExpect(status().isConflict());

        assertThat(applications.findById(UUID.fromString(paymentsId)).orElseThrow().getName()).isEqualTo("payments");
        assertThat(environmentOf(paymentsId, "DEV").getBaseUrl()).isEqualTo("http://pay.example.com");
        assertThat(events.stream(ApplicationUpdated.class)).isEmpty();
    }

    @Test
    void updateWithDuplicateEnvironmentNamesIsABadRequestAndChangesNothing() throws Exception {
        String appId = register(RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com"),
                RegistryJson.env("PROD", "https://orders.example.com")));

        putJson("/api/registrations/" + appId, RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://a.example.com"),
                RegistryJson.env("DEV", "http://b.example.com")))
                .andExpect(status().isBadRequest());

        assertThat(environments.findByApplicationId(UUID.fromString(appId)))
                .extracting(EnvironmentEntity::getName).containsExactlyInAnyOrder("DEV", "PROD");
        assertThat(environmentOf(appId, "DEV").getBaseUrl()).isEqualTo("http://dev.example.com");
    }

    @Test
    void updateRejectsAnInvalidRequest() throws Exception {
        String appId = register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        putJson("/api/registrations/" + appId, RegistryJson.registrationRaw("{\"name\":\"orders\"}"))   // no environments
                .andExpect(status().isBadRequest());

        assertThat(environments.findByApplicationId(UUID.fromString(appId))).hasSize(1);
    }

    @Test
    void updateOfAnUnknownApplicationIsNotFound() throws Exception {
        putJson("/api/registrations/" + UUID.randomUUID(), RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com")))
                .andExpect(status().isNotFound());
    }

    // ---- pause / resume monitoring ------------------------------------------------------------

    @Test
    void statusPausesAndResumesMonitoring() throws Exception {
        String appId = register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        patchJson("/api/applications/" + appId + "/status", "{\"monitoring\":\"PAUSED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monitoring").value("PAUSED"));
        assertThat(applications.findById(UUID.fromString(appId)).orElseThrow().getMonitoring()).isEqualTo("PAUSED");

        patchJson("/api/applications/" + appId + "/status", "{\"monitoring\":\"ACTIVE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monitoring").value("ACTIVE"));
        assertThat(applications.findById(UUID.fromString(appId)).orElseThrow().getMonitoring()).isEqualTo("ACTIVE");

        assertThat(events.stream(ApplicationUpdated.class)).hasSize(2);
    }

    @Test
    void statusRejectsAnythingButActiveOrPaused() throws Exception {
        String appId = register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        patchJson("/api/applications/" + appId + "/status", "{\"monitoring\":\"STOPPED\"}")
                .andExpect(status().isBadRequest());
        patchJson("/api/applications/" + appId + "/status", "{}")
                .andExpect(status().isBadRequest());

        assertThat(applications.findById(UUID.fromString(appId)).orElseThrow().getMonitoring()).isEqualTo("ACTIVE");
        assertThat(events.stream(ApplicationUpdated.class)).isEmpty();
    }

    @Test
    void statusOfAnUnknownApplicationIsNotFound() throws Exception {
        patchJson("/api/applications/" + UUID.randomUUID() + "/status", "{\"monitoring\":\"PAUSED\"}")
                .andExpect(status().isNotFound());
    }

    // ---- validate (dry run) -------------------------------------------------------------------

    @Test
    void validateIsValidWhenEveryHealthEndpointIsUpAndSavesNothing() throws Exception {
        try (StubActuator dev = StubActuator.healthy(); StubActuator prod = StubActuator.healthy()) {
            postJson("/api/registrations/validate", RegistryJson.registration("orders",
                    RegistryJson.env("DEV", dev.baseUrl()),
                    RegistryJson.env("PROD", prod.baseUrl())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(true))
                    .andExpect(jsonPath("$.problems.length()").value(0))
                    .andExpect(jsonPath("$.environments.length()").value(2))
                    .andExpect(jsonPath("$.environments[0].environment").value("DEV"))
                    .andExpect(jsonPath("$.environments[0].health").value("UP"))
                    .andExpect(jsonPath("$.environments[0].responseTimeMs").isNumber())
                    .andExpect(jsonPath("$.environments[1].environment").value("PROD"))
                    .andExpect(jsonPath("$.environments[1].health").value("UP"));
        }

        assertThat(applications.count()).isZero();
        assertThat(environments.count()).isZero();
        assertThat(events.stream(ApplicationRegistered.class)).isEmpty();
    }

    @Test
    void validateReportsAnEnvironmentThatIsDown() throws Exception {
        try (StubActuator dev = StubActuator.down()) {
            postJson("/api/registrations/validate", RegistryJson.registration("orders",
                    RegistryJson.env("DEV", dev.baseUrl())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(false))
                    .andExpect(jsonPath("$.problems.length()").value(1))
                    .andExpect(jsonPath("$.problems[0]").value("Health check for DEV is DOWN"))
                    .andExpect(jsonPath("$.environments[0].health").value("DOWN"))
                    .andExpect(jsonPath("$.environments[0].error").value("HTTP 503"));
        }
    }

    @Test
    void validateReportsAnUnreachableEnvironmentButStillChecksTheOthers() throws Exception {
        try (StubActuator dev = StubActuator.healthy()) {
            postJson("/api/registrations/validate", RegistryJson.registration("orders",
                    RegistryJson.env("DEV", dev.baseUrl()),
                    RegistryJson.env("PROD", StubActuator.unusedUrl())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(false))
                    .andExpect(jsonPath("$.problems.length()").value(1))
                    .andExpect(jsonPath("$.problems[0]").value("Health check for PROD is UNREACHABLE"))
                    .andExpect(jsonPath("$.environments[0].health").value("UP"))
                    .andExpect(jsonPath("$.environments[1].health").value("UNREACHABLE"))
                    .andExpect(jsonPath("$.environments[1].error").isNotEmpty());
        }
    }

    @Test
    void validateReportsAnApplicationNameThatIsAlreadyRegistered() throws Exception {
        register(RegistryJson.registration("orders", RegistryJson.env("DEV", "http://dev.example.com")));

        try (StubActuator dev = StubActuator.healthy()) {
            postJson("/api/registrations/validate", RegistryJson.registration("orders",
                    RegistryJson.env("DEV", dev.baseUrl())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(false))
                    .andExpect(jsonPath("$.problems.length()").value(1))
                    .andExpect(jsonPath("$.problems[0]").value("Application name already registered: orders"));
        }
    }

    @Test
    void validateReportsDuplicateEnvironmentNames() throws Exception {
        try (StubActuator dev = StubActuator.healthy()) {
            postJson("/api/registrations/validate", RegistryJson.registration("orders",
                    RegistryJson.env("DEV", dev.baseUrl()),
                    RegistryJson.env("DEV", dev.baseUrl())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valid").value(false))
                    .andExpect(jsonPath("$.problems[0]").value("Duplicate environment name: DEV"));
        }
    }

    @Test
    void validateRejectsAnInvalidRequestBody() throws Exception {
        postJson("/api/registrations/validate", RegistryJson.registrationRaw("{\"name\":\"orders\"}"))
                .andExpect(status().isBadRequest());
    }
}
