package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.IntegrationTestBase;
import com.cgi.opspilot.platform.events.ApplicationRegistered;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.TransactionException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import tools.jackson.databind.ObjectMapper;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;


class RegistrationApiIT extends IntegrationTestBase {

    @Autowired
    private RegistrationService service;

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private EnvironmentRepository environments;

    @Autowired
    private ObjectMapper objectMapper;


    @Test
    void testRegister_SavesTheApplicationAndAllItsEnvironments() throws Exception {
        MvcResult result = mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"application":{"name":"orders","description":"Orders API","ownerTeam":"payments","criticality":"HIGH",
                                            "notificationTargets":["a@example.com","b@example.com"]},
                             "environments":[
                               {"name":"DEV","baseUrl":"http://dev.example.com/","healthPath":"/health","metricsPath":"/metrics",
                                "springBootAdminName":"orders-dev","metricName":"http.server.errors","metricTag":"status:5xx",
                                "errorThreshold":3,"windowSeconds":120,"logSearch":"index=main app=orders",
                                "deploymentSource":"CLOUD_FOUNDRY","secretRef":"vault:orders-dev"},
                               {"name":"PROD","baseUrl":"https://orders.example.com"}]}"""))
                .andExpect(status().isCreated())
                .andReturn();

        String body = result.getResponse().getContentAsString();

        String appId = JsonPath.read(body, "$.application.id");
        String appCreatedAt = JsonPath.read(body, "$.application.createdAt");
        String devId = JsonPath.read(body, "$.environments[0].id");
        String devCreatedAt = JsonPath.read(body, "$.environments[0].createdAt");
        String prodId = JsonPath.read(body, "$.environments[1].id");
        String prodCreatedAt = JsonPath.read(body, "$.environments[1].createdAt");

        String expectedJson = """
            {
              "application": {
                "id": "%s",
                "name": "orders",
                "description": "Orders API",
                "ownerTeam": "payments",
                "runbookUrl": null,
                "createdAt": "%s",
                "criticality": "HIGH",
                "monitoring": "ACTIVE",
                "notificationTargets": "a@example.com,b@example.com"
              },
              "environments": [
                {
                  "id": "%s",
                  "applicationId": "%s",
                  "name": "DEV",
                  "baseUrl": "http://dev.example.com",
                  "healthPath": "/health",
                  "metricsPath": "/metrics",
                  "deploymentSource": "CLOUD_FOUNDRY",
                  "secretRef": "vault:orders-dev",
                  "logSearch": "index=main app=orders",
                  "enabled": true,
                  "createdAt": "%s",
                  "springBootAdminName": "orders-dev",
                  "metricName": "http.server.errors",
                  "metricTag": "status:5xx",
                  "errorThreshold": 3,
                  "windowSeconds": 120
                },
                {
                  "id": "%s",
                  "applicationId": "%s",
                  "name": "PROD",
                  "baseUrl": "https://orders.example.com",
                  "healthPath": "/actuator/health",
                  "metricsPath": "/actuator/prometheus",
                  "deploymentSource": "NONE",
                  "secretRef": null,
                  "logSearch": null,
                  "enabled": true,
                  "createdAt": "%s",
                  "springBootAdminName": null,
                  "metricName": "logback.events",
                  "metricTag": "level:error",
                  "errorThreshold": 20,
                  "windowSeconds": 300
                }
              ]
            }
            """.formatted(
                appId, appCreatedAt,
                devId, appId, devCreatedAt,
                prodId, appId, prodCreatedAt
        );
        assertThat(objectMapper.readTree(body))
                .isEqualTo(objectMapper.readTree(expectedJson));
       UUID applicationId = UUID.fromString(appId);
        ApplicationEntity app = applications.findById(applicationId).orElseThrow();
        assertThat(app.getOwnerTeam()).isEqualTo("payments");
        assertThat(app.getNotificationTargets()).isEqualTo("a@example.com,b@example.com");

        List<EnvironmentEntity> stored = environments.findByApplicationId(applicationId);
        assertThat(stored).hasSize(2);
    }

    @Test
    void testRegister_WithoutOptionalApplicationFieldsUsesDefaults() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"}]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.application.criticality").value("MEDIUM"))
                .andExpect(jsonPath("$.application.monitoring").value("ACTIVE"))
                .andExpect(jsonPath("$.application.notificationTargets").doesNotExist());
    }


    @Test
    void testRegister_existingAppName_ChangesNothing() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"}]}"""))
                .andExpect(status().isCreated());

        mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"QA","baseUrl":"http://qa.example.com"}]}"""))
                .andExpect(status().isConflict());

        assertThat(applications.count()).isEqualTo(1);
        assertThat(environments.findAll()).extracting(EnvironmentEntity::getName).containsExactly("DEV");
        assertThat(events.stream(ApplicationRegistered.class)).hasSize(1);
    }

    @Test
    void testRegister_DuplicateEnvironmentNames() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://a.example.com"},
                                 {"name":"DEV","baseUrl":"http://b.example.com"}]}"""))
                .andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
        assertThat(environments.count()).isZero();
        assertThat(events.stream(ApplicationRegistered.class)).isEmpty();
    }

    static Stream<Arguments> invalidRegistrations() {
        String okApp = "{\"name\":\"orders\"}";
        String okEnv = "{\"name\":\"DEV\",\"baseUrl\":\"http://dev.example.com\"}";
        return Stream.of(
                Arguments.of("application missing",
                        "{\"environments\":[" + okEnv + "]}"),
                Arguments.of("environments missing",
                        "{\"application\":" + okApp + "}"),
                Arguments.of("environments empty",
                        "{\"application\":" + okApp + ",\"environments\":[]}"),
                Arguments.of("application name blank",
                        "{\"application\":{\"name\":\"\"},\"environments\":[" + okEnv + "]}"),
                Arguments.of("application name over 100 chars",
                        "{\"application\":{\"name\":\"" + "n".repeat(101) + "\"},\"environments\":[" + okEnv + "]}"),
                Arguments.of("criticality not in LOW|MEDIUM|HIGH|CRITICAL",
                        "{\"application\":{\"name\":\"orders\",\"criticality\":\"URGENT\"},\"environments\":[" + okEnv + "]}"),
                Arguments.of("environment name blank",
                        "{\"application\":" + okApp + ",\"environments\":[{\"name\":\"\",\"baseUrl\":\"http://dev.example.com\"}]}"),
                Arguments.of("environment baseUrl not http(s)",
                        "{\"application\":" + okApp + ",\"environments\":[{\"name\":\"DEV\",\"baseUrl\":\"dev.example.com\"}]}"),
                Arguments.of("environment name over 50 chars",
                        "{\"application\":" + okApp + ",\"environments\":[{\"name\":\"" + "n".repeat(51) + "\",\"baseUrl\":\"http://dev.example.com\"}]}"),
                Arguments.of("springBootAdminName over 100 chars",
                        "{\"application\":" + okApp + ",\"environments\":[{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"springBootAdminName\":\"" + "s".repeat(101) + "\"}]}"),
                Arguments.of("unknown deploymentSource",
                        "{\"application\":" + okApp + ",\"environments\":[{\"name\":\"DEV\",\"baseUrl\":\"http://h\",\"deploymentSource\":\"JENKINS\"}]}"));
    }

    @ParameterizedTest(name = "register rejects: {0}")
    @MethodSource("invalidRegistrations")
    void registerRejectsAnInvalidRequest(String label, String body) throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
        assertThat(environments.count()).isZero();
        assertThat(events.stream(ApplicationRegistered.class)).isEmpty();
    }

    @Test
    void testRegister_AllOrNothing_InDatabase() {
        var tooLongPath = "/" + "p".repeat(250);
        var request = new RegistrationRequest(
                new RegistrationRequest.AppPart("atomic-app", null, null, null, null, null),
                List.of(new RegistrationRequest.EnvPart("DEV", "http://dev.example.com", tooLongPath,
                        null, null, null, null, null, null, null, null, null)));

        assertThatThrownBy(() -> service.register(request))
                .isInstanceOfAny(DataAccessException.class, TransactionException.class);

        assertThat(applications.existsByName("atomic-app")).isFalse();
        assertThat(environments.count()).isZero();
    }

    @Test
    void getReturnsTheApplicationWithItsEnvironments() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"},
                                 {"name":"PROD","baseUrl":"https://orders.example.com"}]}"""))
                .andExpect(status().isCreated()), "$.application.id");

        var result = mvc.perform(MockMvcRequestBuilders.get("/api/registrations/" + appId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.id").value(appId))
                .andExpect(jsonPath("$.application.name").value("orders"));
        List<String> names = json(result, "$.environments[*].name");
        assertThat(names).containsExactlyInAnyOrder("DEV", "PROD");
    }

    @Test
    void testuUpdate_MatchesEnvironmentsByNameAddsNewOnesAndRemovesTheRest() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com","errorThreshold":5},
                                 {"name":"PROD","baseUrl":"https://orders.example.com"}]}"""))
                .andExpect(status().isCreated()), "$.application.id");
        UUID devIdBefore = environments.findByApplicationId(UUID.fromString(appId)).stream()
                .filter(e -> e.getName().equals("DEV")).findFirst().orElseThrow().getId();

        var result = mvc.perform(MockMvcRequestBuilders.put("/api/registrations/" + appId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders","description":"changed","criticality":"LOW"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev2.example.com/","errorThreshold":3,"windowSeconds":120},
                                 {"name":"STAGING","baseUrl":"http://staging.example.com"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.description").value("changed"))
                .andExpect(jsonPath("$.application.criticality").value("LOW"))
                .andExpect(jsonPath("$.environments.length()").value(2));
        List<String> names = json(result, "$.environments[*].name");
        assertThat(names).containsExactlyInAnyOrder("DEV", "STAGING");

        List<EnvironmentEntity> stored = environments.findByApplicationId(UUID.fromString(appId));
        assertThat(stored).extracting(EnvironmentEntity::getName).containsExactlyInAnyOrder("DEV", "STAGING");
        EnvironmentEntity dev = stored.stream().filter(e -> e.getName().equals("DEV")).findFirst().orElseThrow();
        assertThat(dev.getId()).isEqualTo(devIdBefore);                       // updated in place, not recreated
        assertThat(dev.getBaseUrl()).isEqualTo("http://dev2.example.com");
        assertThat(dev.getErrorThreshold()).isEqualTo(3);
        assertThat(dev.getWindowSeconds()).isEqualTo(120);

        ApplicationEntity app = applications.findById(UUID.fromString(appId)).orElseThrow();
        assertThat(app.getDescription()).isEqualTo("changed");
        assertThat(app.getCriticality()).isEqualTo("LOW");
    }


    @Test
    void testUpdateCanRenameTheApplication() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"}]}"""))
                .andExpect(status().isCreated()), "$.application.id");

        mvc.perform(MockMvcRequestBuilders.put("/api/registrations/" + appId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders-v2"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application.name").value("orders-v2"));

        assertThat(applications.existsByName("orders")).isFalse();
        assertThat(applications.existsByName("orders-v2")).isTrue();
    }


    @Test
    void testUpdateWithDuplicateEnvironmentNames_badRequest() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"},
                                 {"name":"PROD","baseUrl":"https://orders.example.com"}]}"""))
                .andExpect(status().isCreated()), "$.application.id");

        mvc.perform(MockMvcRequestBuilders.put("/api/registrations/" + appId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://a.example.com"},
                                 {"name":"DEV","baseUrl":"http://b.example.com"}]}"""))
                .andExpect(status().isBadRequest());

        List<EnvironmentEntity> stored = environments.findByApplicationId(UUID.fromString(appId));
        assertThat(stored).extracting(EnvironmentEntity::getName).containsExactlyInAnyOrder("DEV", "PROD");
        assertThat(stored.stream().filter(e -> e.getName().equals("DEV")).findFirst().orElseThrow().getBaseUrl())
                .isEqualTo("http://dev.example.com");
    }

    @Test
    void testUpdateRejectsAnInvalidRequest() throws Exception {
        String appId = json(mvc.perform(MockMvcRequestBuilders.post("/api/registrations")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"application":{"name":"orders"},
                 "environments":[{"name":"DEV","baseUrl":"http://dev.example.com"}]}"""))
                .andExpect(status().isCreated()), "$.application.id");

        mvc.perform(MockMvcRequestBuilders.put("/api/registrations/" + appId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"application\":{\"name\":\"orders\"},\"environments\":[]}"))   // no environments
                .andExpect(status().isBadRequest());

        assertThat(environments.findByApplicationId(UUID.fromString(appId))).hasSize(1);
    }



    @Test
    void testValidate_ValidWhenEveryHealthEndpointIsUpAndSavesNothing() throws Exception {
        try (StubActuator dev = StubActuator.healthy(); StubActuator prod = StubActuator.healthy()) {
            mvc.perform(MockMvcRequestBuilders.post("/api/registrations/validate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                    {"application":{"name":"orders"},
                     "environments":[{"name":"DEV","baseUrl":"%s"},{"name":"PROD","baseUrl":"%s"}]}"""
                    .formatted(dev.baseUrl(), prod.baseUrl())))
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
    void testValidate_RejectsAnInvalidRequestBody() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/registrations/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"application\":{\"name\":\"orders\"},\"environments\":[]}"))
                .andExpect(status().isBadRequest());
    }
}
