package com.cgi.opspilot.platform.registry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** /api/applications/{appId}/environments: CRUD plus the live health / metrics probes. */
class EnvironmentApiIT extends AbstractRegistryIT {

    private static String envs(String appId) {
        return "/api/applications/" + appId + "/environments";
    }

    // ---- create -------------------------------------------------------------------------------

    @Test
    void createAppliesDefaultsAndStripsTheTrailingSlash() throws Exception {
        String appId = createApplication("orders");

        postJson(envs(appId), RegistryJson.env("DEV", "http://localhost:8082/"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.applicationId").value(appId))
                .andExpect(jsonPath("$.name").value("DEV"))
                .andExpect(jsonPath("$.baseUrl").value("http://localhost:8082"))
                .andExpect(jsonPath("$.healthPath").value("/actuator/health"))
                .andExpect(jsonPath("$.metricsPath").value("/actuator/prometheus"))
                .andExpect(jsonPath("$.deploymentSource").value("NONE"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.metricName").value("logback.events"))
                .andExpect(jsonPath("$.metricTag").value("level:error"))
                .andExpect(jsonPath("$.errorThreshold").value(20))
                .andExpect(jsonPath("$.windowSeconds").value(300));
    }

    @Test
    void createStoresEveryOptionalField() throws Exception {
        String appId = createApplication("orders");

        postJson(envs(appId), """
                {"name":"PROD","baseUrl":"https://orders.example.com","healthPath":"/health","metricsPath":"/metrics",
                 "deploymentSource":"AZURE_DEVOPS","secretRef":"vault:orders-prod","logSearch":"index=main app=orders",
                 "enabled":false}""")
                .andExpect(status().isCreated());

        EnvironmentEntity stored = environmentOf(appId, "PROD");
        assertThat(stored.getHealthPath()).isEqualTo("/health");
        assertThat(stored.getMetricsPath()).isEqualTo("/metrics");
        assertThat(stored.getDeploymentSource()).isEqualTo(DeploymentSource.AZURE_DEVOPS);
        assertThat(stored.getSecretRef()).isEqualTo("vault:orders-prod");
        assertThat(stored.getLogSearch()).isEqualTo("index=main app=orders");
        assertThat(stored.isEnabled()).isFalse();
    }

    @Test
    void createKeepsTheDefaultPathsWhenTheyAreBlank() throws Exception {
        String appId = createApplication("orders");

        postJson(envs(appId), """
                {"name":"DEV","baseUrl":"http://localhost:8082","healthPath":"  ","metricsPath":""}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.healthPath").value("/actuator/health"))
                .andExpect(jsonPath("$.metricsPath").value("/actuator/prometheus"));
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                Arguments.of("missing name", "{\"baseUrl\":\"http://localhost:8082\"}"),
                Arguments.of("blank name", "{\"name\":\" \",\"baseUrl\":\"http://localhost:8082\"}"),
                Arguments.of("name over 50 chars", "{\"name\":\"" + "n".repeat(51) + "\",\"baseUrl\":\"http://localhost:8082\"}"),
                Arguments.of("missing baseUrl", "{\"name\":\"DEV\"}"),
                Arguments.of("baseUrl not http(s)", "{\"name\":\"DEV\",\"baseUrl\":\"ftp://localhost\"}"),
                Arguments.of("baseUrl without scheme", "{\"name\":\"DEV\",\"baseUrl\":\"localhost:8082\"}"),
                Arguments.of("secretRef over 200 chars", "{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"secretRef\":\"" + "s".repeat(201) + "\"}"),
                Arguments.of("logSearch over 1000 chars", "{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"logSearch\":\"" + "q".repeat(1001) + "\"}"),
                Arguments.of("unknown deploymentSource", "{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"deploymentSource\":\"JENKINS\"}"));
    }

    @ParameterizedTest(name = "create rejects: {0}")
    @MethodSource("invalidBodies")
    void createRejectsAnInvalidBody(String label, String body) throws Exception {
        String appId = createApplication("orders");

        postJson(envs(appId), body).andExpect(status().isBadRequest());

        assertThat(environments.count()).isZero();
    }

    @Test
    void createForAnUnknownApplicationIsNotFound() throws Exception {
        postJson(envs(UUID.randomUUID().toString()), RegistryJson.env("DEV", "http://localhost:8082"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createWithADuplicateNameInTheSameApplicationIsAConflict() throws Exception {
        String appId = createApplication("orders");
        createEnvironment(appId, "DEV", "http://localhost:8082");

        postJson(envs(appId), RegistryJson.env("DEV", "http://localhost:9999"))
                .andExpect(status().isConflict());

        assertThat(environments.findByApplicationId(UUID.fromString(appId))).hasSize(1);
    }

    @Test
    void theSameEnvironmentNameCanBeUsedByDifferentApplications() throws Exception {
        String ordersId = createApplication("orders");
        String paymentsId = createApplication("payments");

        createEnvironment(ordersId, "DEV", "http://localhost:8082");
        createEnvironment(paymentsId, "DEV", "http://localhost:8083");

        assertThat(environments.count()).isEqualTo(2);
    }

    // ---- list / delete ------------------------------------------------------------------------

    @Test
    void listReturnsOnlyTheEnvironmentsOfThatApplication() throws Exception {
        String ordersId = createApplication("orders");
        String paymentsId = createApplication("payments");
        createEnvironment(ordersId, "DEV", "http://localhost:8082");
        createEnvironment(ordersId, "PROD", "http://orders.example.com");
        createEnvironment(paymentsId, "DEV", "http://localhost:8083");

        List<String> names = json(getJson(envs(ordersId)).andExpect(status().isOk()), "$[*].name");

        assertThat(names).containsExactlyInAnyOrder("DEV", "PROD");
    }

    @Test
    void listForAnUnknownApplicationIsNotFound() throws Exception {
        getJson(envs(UUID.randomUUID().toString())).andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesTheEnvironment() throws Exception {
        String appId = createApplication("orders");
        String envId = createEnvironment(appId, "DEV", "http://localhost:8082");

        delete(envs(appId) + "/" + envId).andExpect(status().isNoContent());

        assertThat(environments.findById(UUID.fromString(envId))).isEmpty();
        assertThat(applications.findById(UUID.fromString(appId))).isPresent();
    }

    @Test
    void deleteThroughTheWrongApplicationIsNotFoundAndDeletesNothing() throws Exception {
        String ordersId = createApplication("orders");
        String paymentsId = createApplication("payments");
        String envId = createEnvironment(ordersId, "DEV", "http://localhost:8082");

        delete(envs(paymentsId) + "/" + envId).andExpect(status().isNotFound());

        assertThat(environments.findById(UUID.fromString(envId))).isPresent();
    }

    @Test
    void deleteOfAnUnknownEnvironmentIsNotFound() throws Exception {
        String appId = createApplication("orders");

        delete(envs(appId) + "/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }

    // ---- probe: /probe and /test/{source} -----------------------------------------------------

    @Test
    void probeReportsUpWhenTheHealthEndpointIsUp() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/probe")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/health"))
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.responseTimeMs").isNumber())
                    .andExpect(jsonPath("$.error").doesNotExist());
        }
    }

    @Test
    void probeReportsDownWhenTheEndpointAnswers503() throws Exception {
        try (StubActuator actuator = StubActuator.down()) {
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/probe")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DOWN"))
                    .andExpect(jsonPath("$.error").value("HTTP 503"));
        }
    }

    @Test
    void probeReadsTheStatusFromTheBodyEvenOnHttp200() throws Exception {
        try (StubActuator actuator = StubActuator.start()
                .reply("/actuator/health", 200, StubActuator.JSON, "{\"status\":\"OUT_OF_SERVICE\"}")) {
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/probe")
                    .andExpect(jsonPath("$.status").value("OUT_OF_SERVICE"));
        }
    }

    @Test
    void probeReportsUnreachableWhenNothingListens() throws Exception {
        String appId = createApplication("orders");
        String envId = createEnvironment(appId, "DEV", StubActuator.unusedUrl());

        getJson(envs(appId) + "/" + envId + "/probe")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNREACHABLE"))
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void probeUsesTheConfiguredHealthPath() throws Exception {
        try (StubActuator actuator = StubActuator.start().reply("/custom/health", 200, StubActuator.JSON, "{\"status\":\"UP\"}")) {
            String appId = createApplication("orders");
            String envId = json(postJson(envs(appId), """
                    {"name":"DEV","baseUrl":"%s","healthPath":"/custom/health"}""".formatted(actuator.baseUrl()))
                    .andExpect(status().isCreated()), "$.id");

            getJson(envs(appId) + "/" + envId + "/probe")
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/custom/health"))
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void probeOfAnEnvironmentOfAnotherApplicationIsNotFound() throws Exception {
        String ordersId = createApplication("orders");
        String paymentsId = createApplication("payments");
        String envId = createEnvironment(ordersId, "DEV", "http://localhost:8082");

        getJson(envs(paymentsId) + "/" + envId + "/probe").andExpect(status().isNotFound());
    }

    @Test
    void testHealthChecksTheHealthEndpoint() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/test/health")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/health"))
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void testMetricsChecksTheMetricsEndpointAndAcceptsANonJsonBody() throws Exception {
        try (StubActuator actuator = StubActuator.start()
                .reply("/actuator/prometheus", 200, StubActuator.TEXT, "# HELP logback_events_total\nlogback_events_total 3\n")) {
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/test/metrics")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/prometheus"))
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void testMetricsReportsDownWhenTheEndpointIsMissing() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {   // serves health only
            String appId = createApplication("orders");
            String envId = createEnvironment(appId, "DEV", actuator.baseUrl());

            getJson(envs(appId) + "/" + envId + "/test/metrics")
                    .andExpect(jsonPath("$.status").value("DOWN"))
                    .andExpect(jsonPath("$.error").value("HTTP 404"));
        }
    }

    @Test
    void testWithAnUnknownSourceIsABadRequest() throws Exception {
        String appId = createApplication("orders");
        String envId = createEnvironment(appId, "DEV", "http://localhost:8082");

        getJson(envs(appId) + "/" + envId + "/test/logs").andExpect(status().isBadRequest());
    }
}
