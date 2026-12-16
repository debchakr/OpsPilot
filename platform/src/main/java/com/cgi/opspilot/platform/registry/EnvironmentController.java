package com.cgi.opspilot.platform.registry;


import com.cgi.opspilot.platform.registry.HealthProbeService.ProbeResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications/{appId}/environments")
public class EnvironmentController {

    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;
    private final HealthProbeService probeService;

    public EnvironmentController(ApplicationRepository applications,
                                 EnvironmentRepository environments,
                                 HealthProbeService probeService) {
        this.applications = applications;
        this.environments = environments;
        this.probeService = probeService;
    }

    @GetMapping
    public List<EnvironmentEntity> list(@PathVariable UUID appId) {
        requireApplication(appId);
        return environments.findByApplicationId(appId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EnvironmentEntity create(@PathVariable UUID appId, @Valid @RequestBody EnvironmentRequest r) {
        requireApplication(appId);
        if (environments.existsByApplicationIdAndName(appId, r.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Environment already exists: " + r.name());
        }
        EnvironmentEntity env = new EnvironmentEntity();
        env.setApplicationId(appId);
        env.setName(r.name());
        env.setBaseUrl(stripTrailingSlash(r.baseUrl()));
        if (r.healthPath() != null && !r.healthPath().isBlank()) env.setHealthPath(r.healthPath());
        if (r.metricsPath() != null && !r.metricsPath().isBlank()) env.setMetricsPath(r.metricsPath());
        if (r.deploymentSource() != null) env.setDeploymentSource(r.deploymentSource());
        env.setSecretRef(r.secretRef());
        env.setLogSearch(r.logSearch());
        if (r.enabled() != null) env.setEnabled(r.enabled());
        return environments.save(env);
    }

    @DeleteMapping("/{envId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID appId, @PathVariable UUID envId) {
        environments.delete(find(appId, envId));
    }

    /** Calls the real actuator health endpoint of this environment and reports the result. */
    @GetMapping("/{envId}/probe")
    public ProbeResult probe(@PathVariable UUID appId, @PathVariable UUID envId) {
        return probeService.probe(find(appId, envId));
    }

    /** Tests one connection of this environment: {@code health} or {@code metrics}. */
    @GetMapping("/{envId}/test/{source}")
    public ProbeResult test(@PathVariable UUID appId, @PathVariable UUID envId, @PathVariable String source) {
        EnvironmentEntity env = find(appId, envId);
        return switch (source) {
            case "health" -> probeService.probe(env);
            case "metrics" -> probeService.probe(env, env.getMetricsPath());
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unknown source '" + source + "'. Use health or metrics.");
        };
    }

    private void requireApplication(UUID appId) {
        if (!applications.existsById(appId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + appId);
        }
    }

    private EnvironmentEntity find(UUID appId, UUID envId) {
        requireApplication(appId);
        return environments.findById(envId)
                .filter(e -> e.getApplicationId().equals(appId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Environment not found: " + envId));
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
