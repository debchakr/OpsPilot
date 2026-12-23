package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.internal.ApplicationController;
import com.cgi.opspilot.platform.registry.internal.ApplicationControllerAdvice;
import com.cgi.opspilot.platform.registry.internal.ApplicationRepository;
import com.cgi.opspilot.platform.registry.internal.ApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.events.config.EventPublicationAutoConfiguration;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ApplicationOpenApiTest.Config.class)
class ApplicationOpenApiTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void generatesSwaggerForTheApplicationResource() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        var result = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/applications'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/applications/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/registrations']").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ApplicationRequest.properties.gitUrl").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationRequest.properties.enabled").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationRequest.properties.errorThreshold").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationRequest.properties.environments").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ApplicationResponse.properties.id").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationResponse.properties.createdAt").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationResponse.properties.gitUrl").exists())
                .andExpect(jsonPath("$.components.schemas.ApplicationEntity").doesNotExist())
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("environmentId", "runbookUrl", "ApplicationEntity",
                "\"monitoring\"", "\"baseUrl\"", "\"healthPath\"", "\"metricsPath\"", "\"deploymentSource\"",
                "\"secretRef\"", "\"logSearch\"", "\"springBootAdminName\"", "\"metricName\"", "\"metricTag\"");
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void queuedEventsFromBeforeTheRefactorRemainReadable() {
        UUID id = UUID.randomUUID();
        MetricEventReceived event = mapper.readValue("""
                {"applicationId":"%s","environmentId":"%s","metric":"errors","value":42,"at":"2026-01-01T10:00:00Z"}
                """.formatted(id, UUID.randomUUID()), MetricEventReceived.class);

        assertThat(event.applicationId()).isEqualTo(id);
        assertThat(event.value()).isEqualTo(42);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, EventPublicationAutoConfiguration.class},
            excludeName = "org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration")
    @Import({ApplicationController.class, ApplicationService.class, ApplicationControllerAdvice.class})
    static class Config {

        @Bean
        ApplicationRepository applications() {
            return mock(ApplicationRepository.class);
        }
    }
}
