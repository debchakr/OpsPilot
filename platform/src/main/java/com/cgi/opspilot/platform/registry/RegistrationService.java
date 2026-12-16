package com.cgi.opspilot.platform.registry;

import com.cgi.opspilot.platform.events.ApplicationRegistered;
import com.cgi.opspilot.platform.events.ApplicationUpdated;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class RegistrationService {

    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;
    private final HealthProbeService probe;
    private final ApplicationEventPublisher events;

    public RegistrationService(ApplicationRepository applications, EnvironmentRepository environments,
                               HealthProbeService probe, ApplicationEventPublisher events) {
        this.applications = applications;
        this.environments = environments;
        this.probe = probe;
        this.events = events;
    }

    @Transactional
    public RegistrationView register(RegistrationRequest r) {
        if (applications.existsByName(r.application().name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Application already exists: " + r.application().name());
        }
        requireUniqueEnvNames(r);
        ApplicationEntity app = applyApp(new ApplicationEntity(), r.application());
        app = applications.save(app);
        List<EnvironmentEntity> saved = new ArrayList<>();
        for (RegistrationRequest.EnvPart part : r.environments()) {
            EnvironmentEntity env = applyEnv(new EnvironmentEntity(), part);
            env.setApplicationId(app.getId());
            saved.add(environments.save(env));
        }
        events.publishEvent(new ApplicationRegistered(app.getId(), app.getName()));
        return new RegistrationView(app, saved);
    }

    /** Full replace of the application settings and its environments (matched by name). */
    @Transactional
    public RegistrationView update(UUID appId, RegistrationRequest r) {
        ApplicationEntity app = find(appId);
        if (!app.getName().equals(r.application().name())
                && applications.existsByName(r.application().name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Application already exists: " + r.application().name());
        }
        requireUniqueEnvNames(r);
        applyApp(app, r.application());
        app = applications.save(app);

        List<EnvironmentEntity> existing = environments.findByApplicationId(appId);
        List<EnvironmentEntity> result = new ArrayList<>();
        Set<String> keep = new HashSet<>();
        for (RegistrationRequest.EnvPart part : r.environments()) {
            keep.add(part.name());
            EnvironmentEntity env = existing.stream().filter(e -> e.getName().equals(part.name()))
                    .findFirst().orElseGet(EnvironmentEntity::new);
            applyEnv(env, part);
            env.setApplicationId(appId);
            result.add(environments.save(env));
        }
        existing.stream().filter(e -> !keep.contains(e.getName())).forEach(environments::delete);
        events.publishEvent(new ApplicationUpdated(app.getId(), app.getName()));
        return new RegistrationView(app, result);
    }

    @Transactional(readOnly = true)
    public RegistrationView get(UUID appId) {
        return new RegistrationView(find(appId), environments.findByApplicationId(appId));
    }

    @Transactional
    public ApplicationEntity setMonitoring(UUID appId, String monitoring) {
        ApplicationEntity app = find(appId);
        app.setMonitoring(monitoring);
        app = applications.save(app);
        events.publishEvent(new ApplicationUpdated(app.getId(), app.getName()));
        return app;
    }

    /** Dry run: checks the request and calls each health endpoint. Saves nothing. */
    public ValidationReport validate(RegistrationRequest r) {
        List<String> problems = new ArrayList<>();
        if (applications.existsByName(r.application().name())) {
            problems.add("Application name already registered: " + r.application().name());
        }
        Set<String> names = new HashSet<>();
        List<ValidationReport.EnvCheck> checks = new ArrayList<>();
        for (RegistrationRequest.EnvPart part : r.environments()) {
            if (!names.add(part.name())) {
                problems.add("Duplicate environment name: " + part.name());
            }
            EnvironmentEntity probeEnv = applyEnv(new EnvironmentEntity(), part);
            HealthProbeService.ProbeResult result = probe.probe(probeEnv);
            if (!"UP".equals(result.status())) {
                problems.add("Health check for " + part.name() + " is " + result.status());
            }
            checks.add(new ValidationReport.EnvCheck(part.name(), result.status(),
                    result.responseTimeMs(), result.error()));
        }
        return new ValidationReport(problems.isEmpty(), problems, checks);
    }

    ApplicationEntity find(UUID appId) {
        return applications.findById(appId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + appId));
    }

    private static void requireUniqueEnvNames(RegistrationRequest r) {
        Set<String> names = new HashSet<>();
        for (RegistrationRequest.EnvPart p : r.environments()) {
            if (!names.add(p.name())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate environment name: " + p.name());
            }
        }
    }

    private static ApplicationEntity applyApp(ApplicationEntity app, RegistrationRequest.AppPart p) {
        app.setName(p.name());
        app.setDescription(p.description());
        app.setOwnerTeam(p.ownerTeam());
        app.setRunbookUrl(p.runbookUrl());
        if (p.criticality() != null) app.setCriticality(p.criticality());
        if (p.notificationTargets() != null) app.setNotificationTargets(String.join(",", p.notificationTargets()));
        return app;
    }

    private static EnvironmentEntity applyEnv(EnvironmentEntity env, RegistrationRequest.EnvPart p) {
        env.setName(p.name());
        String url = p.baseUrl();
        env.setBaseUrl(url.endsWith("/") ? url.substring(0, url.length() - 1) : url);
        if (notBlank(p.healthPath())) env.setHealthPath(p.healthPath());
        if (notBlank(p.metricsPath())) env.setMetricsPath(p.metricsPath());
        env.setSpringBootAdminName(p.springBootAdminName());
        if (notBlank(p.metricName())) env.setMetricName(p.metricName());
        if (notBlank(p.metricTag())) env.setMetricTag(p.metricTag());
        if (p.errorThreshold() != null) env.setErrorThreshold(p.errorThreshold());
        if (p.windowSeconds() != null) env.setWindowSeconds(p.windowSeconds());
        env.setLogSearch(p.logSearch());
        if (p.deploymentSource() != null) env.setDeploymentSource(p.deploymentSource());
        env.setSecretRef(p.secretRef());
        return env;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
