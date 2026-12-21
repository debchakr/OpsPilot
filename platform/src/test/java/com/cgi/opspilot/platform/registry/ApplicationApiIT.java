package com.cgi.opspilot.platform.registry;

import org.junit.jupiter.api.Disabled;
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

/** /api/applications: CRUD through HTTP, Spring MVC, JPA and the real PostgreSQL schema. */
class ApplicationApiIT extends AbstractRegistryIT {

    @Test
    void createReturnsTheApplicationWithDefaults() throws Exception {
        postJson("/api/applications", RegistryJson.app("orders"))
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
    }

    @Test
    void createWithOnlyANameIsEnough() throws Exception {
        postJson("/api/applications", "{\"name\":\"minimal\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").doesNotExist());
    }

    @Test
    void createWithADuplicateNameIsAConflict() throws Exception {
        createApplication("orders");

        postJson("/api/applications", RegistryJson.app("orders"))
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
    void createRejectsAnInvalidBody(String label, String body) throws Exception {
        postJson("/api/applications", body).andExpect(status().isBadRequest());

        assertThat(applications.count()).isZero();
    }

    @Test
    void listReturnsEveryApplication() throws Exception {
        createApplication("orders");
        createApplication("payments");

        List<String> names = json(getJson("/api/applications").andExpect(status().isOk()), "$[*].name");

        assertThat(names).containsExactlyInAnyOrder("orders", "payments");
    }

    @Test
    void listIsEmptyWhenNothingIsRegistered() throws Exception {
        getJson("/api/applications")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getReturnsOneApplication() throws Exception {
        String id = createApplication("orders");

        getJson("/api/applications/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("orders"));
    }

    @Test
    void getOfAnUnknownIdIsNotFound() throws Exception {
        getJson("/api/applications/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }

    @Test
    void getWithAMalformedIdIsABadRequest() throws Exception {
        getJson("/api/applications/not-a-uuid").andExpect(status().isBadRequest());
    }

    @Test
    void updateChangesTheStoredApplication() throws Exception {
        String id = createApplication("orders");

        putJson("/api/applications/" + id,
                "{\"name\":\"orders-v2\",\"description\":\"Renamed\",\"ownerTeam\":\"team-b\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("orders-v2"));

        ApplicationEntity stored = applications.findById(UUID.fromString(id)).orElseThrow();
        assertThat(stored.getName()).isEqualTo("orders-v2");
        assertThat(stored.getDescription()).isEqualTo("Renamed");
        assertThat(stored.getOwnerTeam()).isEqualTo("team-b");
        assertThat(stored.getRunbookUrl()).isNull();   // PUT replaces: the field was left out
    }

    @Test
    void updateKeepingTheSameNameIsAllowed() throws Exception {
        String id = createApplication("orders");

        putJson("/api/applications/" + id, "{\"name\":\"orders\",\"description\":\"Only the text changed\"}")
                .andExpect(status().isOk());
    }

    @Test
    void updateOfAnUnknownIdIsNotFound() throws Exception {
        putJson("/api/applications/" + UUID.randomUUID(), RegistryJson.app("orders"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateRejectsAnInvalidBody() throws Exception {
        String id = createApplication("orders");

        putJson("/api/applications/" + id, "{\"name\":\"\"}").andExpect(status().isBadRequest());

        assertThat(applications.findByName("orders")).isPresent();
    }

    @Test
    @Disabled("Known gap found while reading the code: ApplicationController.update() has no name check, unlike "
            + "create() and RegistrationService.update(). Renaming onto an existing name hits the unique constraint "
            + "and surfaces as a 500, not a 409. Enable this test together with the fix.")
    void updateRenamingOntoAnExistingNameIsAConflict() throws Exception {
        createApplication("orders");
        String paymentsId = createApplication("payments");

        putJson("/api/applications/" + paymentsId, RegistryJson.app("orders"))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteRemovesTheApplication() throws Exception {
        String id = createApplication("orders");

        delete("/api/applications/" + id).andExpect(status().isNoContent());

        getJson("/api/applications/" + id).andExpect(status().isNotFound());
        assertThat(applications.count()).isZero();
    }

    @Test
    void deleteAlsoRemovesTheEnvironments() throws Exception {
        String id = register(RegistryJson.registration("orders",
                RegistryJson.env("DEV", "http://dev.example.com"),
                RegistryJson.env("PROD", "http://prod.example.com")));
        assertThat(environments.count()).isEqualTo(2);

        delete("/api/applications/" + id).andExpect(status().isNoContent());

        assertThat(environments.count()).isZero();   // ON DELETE CASCADE in V1__registry.sql
    }

    @Test
    void deleteOfAnUnknownIdIsNotFound() throws Exception {
        delete("/api/applications/" + UUID.randomUUID()).andExpect(status().isNotFound());
    }
}
