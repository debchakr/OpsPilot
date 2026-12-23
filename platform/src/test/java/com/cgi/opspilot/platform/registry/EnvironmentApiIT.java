package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.IntegrationTestBase;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EnvironmentApiIT extends IntegrationTestBase {

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private EnvironmentRepository environments;

    @Test
    void testCreateEnvironment() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        MvcResult result = mvc.perform(MockMvcRequestBuilders.post(
                                "/api/applications/" + appId + "/environments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name":"DEV","baseUrl":"http://localhost:8082/"}"""))
                .andExpect(status().isCreated())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        String envId = JsonPath.read(body, "$.id");
        String createdAt = JsonPath.read(body, "$.createdAt");

        Map<String, Object> actual = JsonPath.read(body, "$");

        Map<String, Object> expected = new HashMap<>();   // HashMap, because Map.of rejects null values
        expected.put("id", envId);
        expected.put("applicationId", appId);
        expected.put("name", "DEV");
        expected.put("baseUrl", "http://localhost:8082");
        expected.put("healthPath", "/actuator/health");
        expected.put("metricsPath", "/actuator/prometheus");
        expected.put("deploymentSource", "NONE");
        expected.put("secretRef", null);
        expected.put("logSearch", null);
        expected.put("enabled", true);
        expected.put("createdAt", createdAt);
        expected.put("springBootAdminName", null);
        expected.put("metricName", "logback.events");
        expected.put("metricTag", "level:error");
        expected.put("errorThreshold", 20);
        expected.put("windowSeconds", 300);

        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void testCreateEnvironment_StoresEveryOptionalField() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"name":"PROD","baseUrl":"https://orders.example.com","healthPath":"/health","metricsPath":"/metrics",
                 "deploymentSource":"AZURE_DEVOPS","secretRef":"vault:orders-prod","logSearch":"index=main app=orders",
                 "enabled":false}"""))
                .andExpect(status().isCreated());

        EnvironmentEntity stored = environments.findByApplicationId(UUID.fromString(appId)).get(0);
        assertThat(stored.getName()).isEqualTo("PROD");
        assertThat(stored.getHealthPath()).isEqualTo("/health");
        assertThat(stored.getMetricsPath()).isEqualTo("/metrics");
        assertThat(stored.getDeploymentSource()).isEqualTo(DeploymentSource.AZURE_DEVOPS);
        assertThat(stored.getSecretRef()).isEqualTo("vault:orders-prod");
        assertThat(stored.getLogSearch()).isEqualTo("index=main app=orders");
        assertThat(stored.isEnabled()).isFalse();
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
    void testCreateEnvironment_RejectsAnInvalidBody(String label, String body) throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isBadRequest());

        assertThat(environments.count()).isZero();
    }

    @Test
    void testCreateEnvironment_UnknownApplicationIsNotFound() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + UUID.randomUUID() + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"DEV\",\"baseUrl\":\"http://localhost:8082\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void testCreateEnvironment_SameEnvironmentNameCanBeUsedByDifferentApplications() throws Exception {
        String ordersId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");
        String paymentsId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"payments\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + ordersId + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"DEV\",\"baseUrl\":\"http://localhost:8082\"}"))
                .andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + paymentsId + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"DEV\",\"baseUrl\":\"http://localhost:8083\"}"))
                .andExpect(status().isCreated());

        assertThat(environments.count()).isEqualTo(2);
    }


    @Test
    void testCreateEnvironment_listForAnUnknownApplicationIsNotFound() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + UUID.randomUUID() + "/environments")).andExpect(status().isNotFound());
    }

    @Test
    void testDelete_RemovesTheEnvironment() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");
        String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"DEV\",\"baseUrl\":\"http://localhost:8082\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.delete("/api/applications/" + appId + "/environments/" + envId)).andExpect(status().isNoContent());

        assertThat(environments.findById(UUID.fromString(envId))).isEmpty();
        assertThat(applications.findById(UUID.fromString(appId))).isPresent();
    }

    @Test
    void testDelete_UnknownEnvironmentIsNotFound() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.delete("/api/applications/" + appId + "/environments/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    // ---- probe: /probe and /test/{source} -----------------------------------------------------

    @Test
    void testProbe_ReportsUpWhenTheHealthEndpointIsUp() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/probe"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/health"))
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.responseTimeMs").isNumber())
                    .andExpect(jsonPath("$.error").doesNotExist());
        }
    }

    @Test
    void testProbe_Error503() throws Exception {
        try (StubActuator actuator = StubActuator.down()) {
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/probe"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DOWN"))
                    .andExpect(jsonPath("$.error").value("HTTP 503"));
        }
    }

    @Test
    void testProbe_ReadsTheStatusFromTheBodyEvenOnHttp200() throws Exception {
        try (StubActuator actuator = StubActuator.start()
                .reply("/actuator/health", 200, StubActuator.JSON, "{\"status\":\"OUT_OF_SERVICE\"}")) {
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/probe"))
                    .andExpect(jsonPath("$.status").value("OUT_OF_SERVICE"));
        }
    }



    @Test
    void testHealthChecks_TheHealthEndpoint() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/test/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/health"))
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void testMetricsChecks() throws Exception {
        try (StubActuator actuator = StubActuator.start()
                .reply("/actuator/prometheus", 200, StubActuator.TEXT, "# HELP logback_events_total\nlogback_events_total 3\n")) {
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/test/metrics"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value(actuator.baseUrl() + "/actuator/prometheus"))
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }

    @Test
    void testMetrics_ReportsDownWhenTheEndpointIsMissing() throws Exception {
        try (StubActuator actuator = StubActuator.healthy()) {   // serves health only
            String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"orders\"}"))
                    .andExpect(status().isCreated()), "$.id");
            String envId = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications/" + appId + "/environments")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"DEV\",\"baseUrl\":\"" + actuator.baseUrl() + "\"}"))
                    .andExpect(status().isCreated()), "$.id");

            mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + appId + "/environments/" + envId + "/test/metrics"))
                    .andExpect(jsonPath("$.status").value("DOWN"))
                    .andExpect(jsonPath("$.error").value("HTTP 404"));
        }
    }

}
