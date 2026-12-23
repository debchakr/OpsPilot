package com.cgi.opspilot.platform.intake;

import com.cgi.opspilot.platform.events.MetricEventReceived;
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Event Intake: accepts a reading, resolves the application, hands it on. It decides nothing. */
@RestController
@RequiredArgsConstructor
@Slf4j
@RequestMapping("/api/events")
public class EventIntakeController {

  private final ApplicationRepository applications;
  private final ApplicationEventPublisher events;

  @PostMapping("/spring-admin")
  @ResponseStatus(HttpStatus.ACCEPTED)
  @Transactional
  public Map<String, Object> springAdmin(@Valid @RequestBody MetricEventRequest r) {
    ApplicationEntity app =
        applications
            .findByName(r.application())
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Unknown application: " + r.application()));
    if (!app.isEnabled()) {
      return Map.of("accepted", false, "reason", "monitoring is disabled for " + app.getName());
    }
    String metric = r.metric();
    Instant at = r.timestamp() == null ? Instant.now() : r.timestamp();
    events.publishEvent(new MetricEventReceived(app.getId(), metric, r.value(), at));
    log.debug("Metric reading {}={} for {}", metric, r.value(), app.getName());
    return Map.of("accepted", true, "application", app.getName());
  }
}
