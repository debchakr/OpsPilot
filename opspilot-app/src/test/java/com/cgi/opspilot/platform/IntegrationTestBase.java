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

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("it")
@RecordApplicationEvents
public abstract class IntegrationTestBase {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected ApplicationEvents events;

    protected MockMvc mvc;

    @BeforeEach
    protected void resetState() {
        mvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        jdbc.execute("TRUNCATE TABLE applications CASCADE");
    }

}
