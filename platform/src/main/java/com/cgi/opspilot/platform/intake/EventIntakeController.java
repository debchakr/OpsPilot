package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Event Intake: accepts a reading, resolves the application, hands it on. It decides nothing. */
@RestController
@RequestMapping("/api/events")
public class EventIntakeController {

    private static final Logger log = LoggerFactory.getLogger(EventIntakeController.class);

    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;
    private final ApplicationEventPublisher events;

    public EventIntakeController(ApplicationRepository applications, EnvironmentRepository environments,
                                 ApplicationEventPublisher events) {
        this.applications = applications;
        this.environments = environments;
        this.events = events;
    }

    @PostMapping("/spring-admin")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public Map<String, Object> springAdmin(@Valid @RequestBody MetricEventRequest r) {
        ApplicationEntity app = applications.findByName(r.application()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown application: " + r.application()));
        if ("PAUSED".equals(app.getMonitoring())) {
            return Map.of("accepted", false, "reason", "monitoring is paused for " + app.getName());
        }
        EnvironmentEntity env = resolveEnvironment(app, r.environment());
        String metric = r.metric() == null || r.metric().isBlank() ? env.getMetricName() : r.metric();
        Instant at = r.timestamp() == null ? Instant.now() : r.timestamp();
        events.publishEvent(new MetricEventReceived(app.getId(), env.getId(), metric, r.value(), at));
        log.debug("Metric reading {}={} for {}/{}", metric, r.value(), app.getName(), env.getName());
        return Map.of("accepted", true, "application", app.getName(), "environment", env.getName());
    }

    private EnvironmentEntity resolveEnvironment(ApplicationEntity app, String name) {
        List<EnvironmentEntity> all = environments.findByApplicationId(app.getId());
        if (name != null && !name.isBlank()) {
            return all.stream().filter(e -> e.getName().equalsIgnoreCase(name)).findFirst().orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Unknown environment '" + name + "' for " + app.getName()));
        }
        List<EnvironmentEntity> enabled = all.stream().filter(EnvironmentEntity::isEnabled).toList();
        if (enabled.size() != 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Send 'environment': " + app.getName() + " has " + enabled.size() + " enabled environments");
        }
        return enabled.get(0);
    }
}
