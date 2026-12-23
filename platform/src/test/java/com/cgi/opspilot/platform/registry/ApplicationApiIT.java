package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApplicationApiIT extends IntegrationTestBase {

    @Autowired
    private ApplicationRepository applications;

    @Autowired
    private EnvironmentRepository environments;


    @Test
    void testCreateReturnsTheApplicationWithDefaults() throws Exception {
        var result =mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"name":"orders","description":"Sample","ownerTeam":"team-a",
                 "runbookUrl":"https://wiki.example.com/runbook"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("orders"))
                .andExpect(jsonPath("$.description").value("Sample"))
                .andExpect(jsonPath("$.ownerTeam").value("team-a"))
                .andExpect(jsonPath("$.runbookUrl").value("https://wiki.example.com/runbook"))
                .andExpect(jsonPath("$.criticality").value("MEDIUM"))
                .andExpect(jsonPath("$.monitoring").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").exists());

        assertThat(applications.findByName("orders")).isPresent();
        Map<String, Object> body = json(result, "$");
        assertThat(body).containsOnlyKeys("id", "name", "description", "ownerTeam", "runbookUrl",
                "createdAt", "criticality", "monitoring", "notificationTargets");
    }

    @Test
    void testCreateWithOnlyANameIsEnough() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"minimal\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").doesNotExist());
    }

    @Test
    void testCreateWithADuplicateNameIsAConflict() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}")).andExpect(status().isCreated());

        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isConflict());
        assertThat(applications.count()).isEqualTo(1);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                Arguments.of("missing name", "{}"),
                Arguments.of("blank name", "{\"name\":\"  \"}"),
                Arguments.of("name over 100 chars", "{\"name\":\"" + "n".repeat(101) + "\"}"),
                Arguments.of("description over 500 chars", "{\"name\":\"x\",\"description\":\"" + "d".repeat(501) + "\"}"),
                Arguments.of("ownerTeam over 100 chars", "{\"name\":\"x\",\"ownerTeam\":\"" + "t".repeat(101) + "\"}"),
                Arguments.of("runbookUrl over 500 chars", "{\"name\":\"x\",\"runbookUrl\":\"" + "u".repeat(501) + "\"}"),
                Arguments.of("malformed JSON", "{\"name\":"));
    }

    @ParameterizedTest(name = "create rejects: {0}")
    @MethodSource("invalidBodies")
    void testCreateRejectsAnInvalidBody(String label, String body) throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
    }

    @Test
    void testListReturnsEveryApplication() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}")).andExpect(status().isCreated());
        mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"payments\"}")).andExpect(status().isCreated());

        List<String> names = json(mvc.perform(MockMvcRequestBuilders.get("/api/applications")).andExpect(status().isOk()), "$[*].name");

        assertThat(names).containsExactlyInAnyOrder("orders", "payments");
    }

    @Test
    void testListIsEmptyWhenNothingIsRegistered() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }



    @Test
    void testUpdateChangesTheStoredApplication() throws Exception {
        String id = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"name":"orders","runbookUrl":"https://wiki.example.com/runbook"}"""))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.put("/api/applications/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders-v2\",\"description\":\"Renamed\",\"ownerTeam\":\"team-b\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("orders-v2"));

        ApplicationEntity stored = applications.findById(UUID.fromString(id)).orElseThrow();
        assertThat(stored.getName()).isEqualTo("orders-v2");
        assertThat(stored.getDescription()).isEqualTo("Renamed");
        assertThat(stored.getOwnerTeam()).isEqualTo("team-b");
        assertThat(stored.getRunbookUrl()).isNull();
    }


    @Test
    void testUpdateRejectsAnInvalidBody() throws Exception {
        String id = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.put("/api/applications/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}")).andExpect(status().isBadRequest());

        assertThat(applications.findByName("orders")).isPresent();
    }

    @Test
    void testDeleteRemovesTheApplication() throws Exception {
        String id = json(mvc.perform(MockMvcRequestBuilders.post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"orders\"}"))
                .andExpect(status().isCreated()), "$.id");

        mvc.perform(MockMvcRequestBuilders.delete("/api/applications/" + id))
                .andExpect(status().isNoContent());

        mvc.perform(MockMvcRequestBuilders.get("/api/applications/" + id)).andExpect(status().isNotFound());
        assertThat(applications.count()).isZero();
    }


    @Test
    void testDeleteOfAnUnknownIdIsNotFound() throws Exception {
        mvc.perform(MockMvcRequestBuilders.delete("/api/applications/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }
}
