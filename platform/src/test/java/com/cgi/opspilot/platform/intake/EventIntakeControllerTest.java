package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EventIntakeControllerTest {

    @Test
    void acceptsAnApplicationReadingWithoutAnEnvironment() {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        ApplicationEntity app = ApplicationEntity.builder().id(UUID.randomUUID()).name("orders").build();
        when(applications.findByName("orders")).thenReturn(Optional.of(app));
        Instant at = Instant.parse("2026-01-01T10:00:00Z");

        var response = new EventIntakeController(applications, events)
                .springAdmin(new MetricEventRequest("orders", "custom.errors", 13.0, at));

        assertThat(response).containsEntry("accepted", true).doesNotContainKey("environment");
        verify(events).publishEvent(new MetricEventReceived(app.getId(), "custom.errors", 13, at));
    }

    @Test
    void enabledIsTheOnlyMonitoringSwitch() {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        ApplicationEntity app = ApplicationEntity.builder().id(UUID.randomUUID()).name("orders").enabled(false).build();
        when(applications.findByName("orders")).thenReturn(Optional.of(app));
        EventIntakeController controller = new EventIntakeController(applications, events);
        Instant at = Instant.parse("2026-01-01T10:00:00Z");
        MetricEventRequest request = new MetricEventRequest("orders", "logback.events", 13.0, at);

        assertThat(controller.springAdmin(request)).containsEntry("accepted", false);
        verifyNoInteractions(events);

        when(applications.findByName("orders"))
                .thenReturn(Optional.of(app.toBuilder().enabled(true).build()));
        assertThat(controller.springAdmin(request)).containsEntry("accepted", true);

        verify(events).publishEvent(new MetricEventReceived(app.getId(), "logback.events", 13, at));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"\"", "\" \""})
    void rejectsReadingsWithoutAMetricName(String metric) throws Exception {
        ApplicationRepository applications = mock(ApplicationRepository.class);
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        var mvc = MockMvcBuilders.standaloneSetup(new EventIntakeController(applications, events)).build();

        mvc.perform(post("/api/events/spring-admin")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                {
                  "application": "orders",
                  "metric": %s,
                  "value": 13
                }
                """.formatted(metric)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(applications, events);
    }
}
