package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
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

import java.util.UUID;

/** The self-registration endpoints used by the front end. */
@RestController
@Validated
@RequestMapping("/api")
public class RegistrationController {

    private final RegistrationService service;

    public RegistrationController(RegistrationService service) {
        this.service = service;
    }

    @PostMapping("/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationView register(@Valid @RequestBody RegistrationRequest request) {
        return service.register(request);
    }

    @PostMapping("/registrations/validate")
    public ValidationReport validate(@Valid @RequestBody RegistrationRequest request) {
        return service.validate(request);
    }

    @GetMapping("/registrations/{appId}")
    public RegistrationView get(@PathVariable UUID appId) {
        return service.get(appId);
    }

    @PutMapping("/registrations/{appId}")
    public RegistrationView update(@PathVariable UUID appId, @Valid @RequestBody RegistrationRequest request) {
        return service.update(appId, request);
    }

    public record StatusRequest(@jakarta.validation.constraints.NotNull @Pattern(regexp = "ACTIVE|PAUSED", message = "must be ACTIVE or PAUSED")
                                String monitoring) {
    }

    @PatchMapping("/applications/{appId}/status")
    public ApplicationEntity status(@PathVariable UUID appId, @Valid @RequestBody StatusRequest request) {
        return service.setMonitoring(appId, request.monitoring());
    }
}
