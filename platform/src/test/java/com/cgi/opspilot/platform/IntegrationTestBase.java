package com.cgi.opspilot.platform;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Base class for the platform's integration tests.
 *
 * <ul>
 *   <li>Boots the whole application against a real PostgreSQL. Flyway runs the real migrations, and
 *       {@code ddl-auto: validate} checks every entity against the migrated schema.</li>
 *   <li>The database comes from {@link TestcontainersConfiguration} (pgvector image, one container per test
 *       JVM, wired in with {@code @ServiceConnection}).</li>
 *   <li>Profile {@code it} ({@code src/test/resources/application-it.yml}) turns off sample data, Splunk and
 *       Ollama, so a test never reaches an external system.</li>
 *   <li>Every test starts with empty registry tables (everything hangs off {@code applications}).</li>
 * </ul>
 *
 * Tests named {@code *IT} are run by Maven Failsafe ({@code mvn verify}) and need a Docker daemon.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("it")
@RecordApplicationEvents
public abstract class IntegrationTestBase {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    protected JdbcTemplate jdbc;

    /** Spring events published during the current test (see {@link RecordApplicationEvents}). */
    @Autowired
    protected ApplicationEvents events;

    protected MockMvc mvc;

    @BeforeEach
    protected void resetState() {
        mvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        // CASCADE also empties environments, incidents, anomaly_state, evidence, knowledge ... (all FK children)
        jdbc.execute("TRUNCATE TABLE applications CASCADE");
    }

    // ---- HTTP helpers -------------------------------------------------------------------------

    protected ResultActions getJson(String url) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(url));
    }

    protected ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions putJson(String url, String json) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions patchJson(String url, String json) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.patch(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions delete(String url) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete(url));
    }

    // ---- response helpers ---------------------------------------------------------------------

    protected static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    /** Reads one value (or list) out of the response body with a JsonPath expression. */
    protected static <T> T json(ResultActions result, String path) throws Exception {
        return JsonPath.read(body(result), path);
    }
}
