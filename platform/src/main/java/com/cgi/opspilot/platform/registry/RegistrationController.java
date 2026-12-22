package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The self-registration endpoints used by the front end. */
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/registrations")
public class RegistrationController {

  private final RegistrationService servregistrationServicece;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public RegistrationView register(@Valid @RequestBody RegistrationRequest request) {
    return servregistrationServicece.register(request);
  }

  @PostMapping("/validate")
  public ValidationReport validate(@Valid @RequestBody RegistrationRequest request) {
    return servregistrationServicece.validate(request);
  }

  @GetMapping("/{appId}")
  public RegistrationView get(@PathVariable UUID appId) {
    return servregistrationServicece.get(appId);
  }

  @PutMapping("/{appId}")
  public RegistrationView update(
      @PathVariable UUID appId, @Valid @RequestBody RegistrationRequest request) {
    return servregistrationServicece.update(appId, request);
  }

  public record StatusRequest(
      @jakarta.validation.constraints.NotNull
          @Pattern(regexp = "ACTIVE|PAUSED", message = "must be ACTIVE or PAUSED")
          String monitoring) {}

  @PatchMapping("/{appId}/application/status")
  public ApplicationEntity status(
      @PathVariable UUID appId, @Valid @RequestBody StatusRequest request) {
    return servregistrationServicece.setMonitoring(appId, request.monitoring());
  }
}
