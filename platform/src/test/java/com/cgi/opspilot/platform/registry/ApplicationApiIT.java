package com.cgi.opspilot.platform.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cgi.opspilot.platform.IntegrationTestBase;
import com.cgi.opspilot.platform.registry.internal.ApplicationEntity;
import com.cgi.opspilot.platform.registry.internal.ApplicationRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.ObjectMapper;

class ApplicationApiIT extends IntegrationTestBase {

  @Autowired private ApplicationRepository applications;

  @Autowired private ObjectMapper mapper;

  @Test
  void testCreateReturnsTheApplicationWithDefaults() throws Exception {
    var result =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders",
                  "description": "Sample",
                  "ownerTeam": "team-a",
                  "gitUrl": "https://github.com/acme/orders.git"
                }
                """))
            .andExpect(status().isCreated());

    ApplicationEntity stored = applications.findByName("orders").orElseThrow();
    String response = result.andReturn().getResponse().getContentAsString();
    String createdAt = JsonPath.read(response, "$.createdAt");
    JSONAssert.assertEquals(
        """
                {
                  "id": "%s",
                  "name": "orders",
                  "description": "Sample",
                  "ownerTeam": "team-a",
                  "gitUrl": "https://github.com/acme/orders.git",
                  "createdAt": "%s",
                  "criticality": "MEDIUM",
                  "enabled": true,
                  "errorThreshold": 20,
                  "windowSeconds": 300
                }
                """
            .formatted(stored.getId(), createdAt),
        response,
        JSONCompareMode.STRICT);
    result.andExpect(header().string("Location", "/applications/" + stored.getId()));
  }

  @Test
  void testCreateWithOnlyANameIsEnough() throws Exception {
    var result =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "minimal"
                }
                """))
            .andExpect(status().isCreated());

    ApplicationEntity stored = applications.findByName("minimal").orElseThrow();
    String response = result.andReturn().getResponse().getContentAsString();
    String createdAt = JsonPath.read(response, "$.createdAt");
    JSONAssert.assertEquals(
        defaultApplication(stored.getId(), "minimal", createdAt), response, JSONCompareMode.STRICT);
  }

  @Test
  void testCreateWithADuplicateNameIsAConflict() throws Exception {
    String request =
        """
                {
                  "name": "orders"
                }
                """;
    mvc.perform(
            MockMvcRequestBuilders.post("/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
        .andExpect(status().isCreated());

    mvc.perform(
            MockMvcRequestBuilders.post("/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
        .andExpect(status().isConflict());
    assertThat(applications.count()).isEqualTo(1);
  }

  @Test
  void testCreateRejectsAnInvalidBody() throws Exception {
    mvc.perform(
            MockMvcRequestBuilders.post("/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                {
                  "name": ""
                }
                """))
        .andExpect(status().isBadRequest());

    assertThat(applications.count()).isZero();
  }

  @Test
  void testListReturnsEveryApplication() throws Exception {
    Instant createdAt = Instant.parse("2026-01-01T10:00:00Z");
    ApplicationEntity orders =
        applications.saveAndFlush(
            ApplicationEntity.builder().name("orders").createdAt(createdAt).build());
    ApplicationEntity payments =
        applications.saveAndFlush(
            ApplicationEntity.builder().name("payments").createdAt(createdAt).build());

    var result =
        mvc.perform(MockMvcRequestBuilders.get("/applications")).andExpect(status().isOk());
    var actualApplications = mapper.readTree(result.andReturn().getResponse().getContentAsString());
    assertThat(actualApplications.isArray()).isTrue();
    var sortedApplications =
        StreamSupport.stream(actualApplications.spliterator(), false)
            .sorted(Comparator.comparing(application -> application.path("name").asString()))
            .toList();

    String expectedJson =
        """
                [
                  {
                    "id": "%s",
                    "name": "orders",
                    "description": null,
                    "ownerTeam": null,
                    "gitUrl": null,
                    "createdAt": "%s",
                    "criticality": "MEDIUM",
                    "enabled": true,
                    "errorThreshold": 20,
                    "windowSeconds": 300
                  },
                  {
                    "id": "%s",
                    "name": "payments",
                    "description": null,
                    "ownerTeam": null,
                    "gitUrl": null,
                    "createdAt": "%s",
                    "criticality": "MEDIUM",
                    "enabled": true,
                    "errorThreshold": 20,
                    "windowSeconds": 300
                  }
                ]
                """
            .formatted(orders.getId(), createdAt, payments.getId(), createdAt);
    String actualJson = mapper.writeValueAsString(sortedApplications);

    JSONAssert.assertEquals(expectedJson, actualJson, JSONCompareMode.STRICT);
  }

  @Test
  void testListIsEmptyWhenNothingIsRegistered() throws Exception {
    var result =
        mvc.perform(MockMvcRequestBuilders.get("/applications")).andExpect(status().isOk());

    JSONAssert.assertEquals(
        "[]", result.andReturn().getResponse().getContentAsString(), JSONCompareMode.STRICT);
  }

  @Test
  void testUpdateChangesTheStoredApplication() throws Exception {
    var created =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders",
                  "gitUrl": "https://github.com/acme/orders.git",
                  "errorThreshold": 3,
                  "enabled": false
                }
                """))
            .andExpect(status().isCreated());
    String id = JsonPath.read(created.andReturn().getResponse().getContentAsString(), "$.id");
    Instant createdAt = applications.findById(UUID.fromString(id)).orElseThrow().getCreatedAt();

    var result =
        mvc.perform(
                MockMvcRequestBuilders.put("/applications/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders-v2",
                  "description": "Renamed",
                  "ownerTeam": "team-b"
                }
                """))
            .andExpect(status().isOk());

    JSONAssert.assertEquals(
        """
                {
                  "id": "%s",
                  "name": "orders-v2",
                  "description": "Renamed",
                  "ownerTeam": "team-b",
                  "gitUrl": null,
                  "createdAt": "%s",
                  "criticality": "MEDIUM",
                  "enabled": true,
                  "errorThreshold": 20,
                  "windowSeconds": 300
                }
                """
            .formatted(id, createdAt),
        result.andReturn().getResponse().getContentAsString(),
        JSONCompareMode.STRICT);

    ApplicationEntity stored = applications.findById(UUID.fromString(id)).orElseThrow();
    assertThat(stored.getName()).isEqualTo("orders-v2");
    assertThat(stored.getDescription()).isEqualTo("Renamed");
    assertThat(stored.getOwnerTeam()).isEqualTo("team-b");
    assertThat(stored.getGitUrl()).isNull();
    assertThat(stored.getErrorThreshold()).isEqualTo(20);
    assertThat(stored.isEnabled()).isTrue();
  }

  @Test
  void testUpdateRejectsAnInvalidBody() throws Exception {
    var created =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders"
                }
                """))
            .andExpect(status().isCreated());
    String id = JsonPath.read(created.andReturn().getResponse().getContentAsString(), "$.id");

    mvc.perform(
            MockMvcRequestBuilders.put("/applications/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                {
                  "name": ""
                }
                """))
        .andExpect(status().isBadRequest());

    assertThat(applications.findByName("orders")).isPresent();
  }

  @Test
  void testDeleteRemovesTheApplication() throws Exception {
    var created =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders"
                }
                """))
            .andExpect(status().isCreated());
    String id = JsonPath.read(created.andReturn().getResponse().getContentAsString(), "$.id");

    mvc.perform(MockMvcRequestBuilders.delete("/applications/" + id))
        .andExpect(status().isNoContent());

    mvc.perform(MockMvcRequestBuilders.get("/applications/" + id)).andExpect(status().isNotFound());
    assertThat(applications.count()).isZero();
  }

  @Test
  void testDeleteOfAnUnknownIdIsNotFound() throws Exception {
    mvc.perform(MockMvcRequestBuilders.delete("/applications/" + UUID.randomUUID()))
        .andExpect(status().isNotFound());
  }

  @Test
  void monitoringSettingsRoundTripThroughCreateGetAndReplace() throws Exception {
    var created =
        mvc.perform(
                MockMvcRequestBuilders.post("/applications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders",
                  "gitUrl": "git@github.com:acme/orders.git",
                  "enabled": false,
                  "errorThreshold": 3,
                  "windowSeconds": 120,
                  "criticality": "HIGH"
                }
                """))
            .andExpect(status().isCreated());
    String response = created.andReturn().getResponse().getContentAsString();
    String id = JsonPath.read(response, "$.id");
    String createdAt = JsonPath.read(response, "$.createdAt");
    String expected =
        """
                {
                  "id": "%s",
                  "name": "orders",
                  "description": null,
                  "ownerTeam": null,
                  "gitUrl": "git@github.com:acme/orders.git",
                  "createdAt": "%s",
                  "criticality": "HIGH",
                  "enabled": false,
                  "errorThreshold": 3,
                  "windowSeconds": 120
                }
                """;
    JSONAssert.assertEquals(expected.formatted(id, createdAt), response, JSONCompareMode.STRICT);

    Instant storedCreatedAt =
        applications.findById(UUID.fromString(id)).orElseThrow().getCreatedAt();
    var retrieved =
        mvc.perform(MockMvcRequestBuilders.get("/applications/" + id)).andExpect(status().isOk());
    JSONAssert.assertEquals(
        expected.formatted(id, storedCreatedAt),
        retrieved.andReturn().getResponse().getContentAsString(),
        JSONCompareMode.STRICT);

    var updated =
        mvc.perform(
                MockMvcRequestBuilders.put("/applications/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                {
                  "name": "orders",
                  "errorThreshold": 7,
                  "windowSeconds": 60
                }
                """))
            .andExpect(status().isOk());

    JSONAssert.assertEquals(
        """
                {
                  "id": "%s",
                  "name": "orders",
                  "description": null,
                  "ownerTeam": null,
                  "gitUrl": null,
                  "createdAt": "%s",
                  "criticality": "MEDIUM",
                  "enabled": true,
                  "errorThreshold": 7,
                  "windowSeconds": 60
                }
                """
            .formatted(id, storedCreatedAt),
        updated.andReturn().getResponse().getContentAsString(),
        JSONCompareMode.STRICT);

    ApplicationEntity stored = applications.findById(UUID.fromString(id)).orElseThrow();
    assertThat(stored.getErrorThreshold()).isEqualTo(7);
    assertThat(stored.getWindowSeconds()).isEqualTo(60);
    assertThat(stored.isEnabled()).isTrue();
    assertThat(stored.getCriticality()).isEqualTo("MEDIUM");
    assertThat(stored.getGitUrl()).isNull();
  }

  @Test
  void updateDuplicateNameRollsBackAndUnknownIdIsNotFound() throws Exception {
    ApplicationEntity first = ApplicationEntity.builder().name("orders").build();
    applications.saveAndFlush(first);
    ApplicationEntity second = ApplicationEntity.builder().name("payments").build();
    second = applications.saveAndFlush(second);

    mvc.perform(
            MockMvcRequestBuilders.put("/applications/" + second.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                {
                  "name": "orders"
                }
                """))
        .andExpect(status().isConflict());
    assertThat(applications.findByName("payments")).isPresent();

    mvc.perform(
            MockMvcRequestBuilders.put("/applications/" + UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                {
                  "name": "missing"
                }
                """))
        .andExpect(status().isNotFound());
  }

  private static String defaultApplication(UUID id, String name, String createdAt) {
    return """
                {
                  "id": "%s",
                  "name": "%s",
                  "description": null,
                  "ownerTeam": null,
                  "gitUrl": null,
                  "createdAt": "%s",
                  "criticality": "MEDIUM",
                  "enabled": true,
                  "errorThreshold": 20,
                  "windowSeconds": 300
                }
                """
        .formatted(id, name, createdAt);
  }
}
