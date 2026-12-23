package com.cgi.opspilot.platform;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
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
 *   <li>Profile {@code it} ({@code src/test/resources/application-it.yml}) turns off Splunk and
 *       Ollama, so a test never reaches an external system.</li>
 *   <li>Every test starts with empty registry tables (everything hangs off {@code applications}).</li>
 * </ul>
 *
 * Tests named {@code *IT} are run by Maven Surefire ({@code mvn test}) and need a Docker daemon.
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
        // CASCADE also empties incidents, anomaly_state, evidence, knowledge ... (all FK children)
        jdbc.execute("TRUNCATE TABLE applications CASCADE");
    }

}
