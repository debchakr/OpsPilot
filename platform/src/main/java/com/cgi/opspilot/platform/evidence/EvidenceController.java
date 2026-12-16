package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class EvidenceController {

    private final EvidenceRepository repository;
    private final ApplicationRepository applications;
    private final EnvironmentRepository environments;
    private final SplunkEvidenceClient splunk;

    public EvidenceController(EvidenceRepository repository, ApplicationRepository applications,
                              EnvironmentRepository environments, SplunkEvidenceClient splunk) {
        this.repository = repository;
        this.applications = applications;
        this.environments = environments;
        this.splunk = splunk;
    }

    @GetMapping("/incidents/{incidentId}/evidence")
    public List<Map<String, Object>> evidence(@PathVariable UUID incidentId) {
        return repository.forIncident(incidentId);
    }

    /** Troubleshooting: shows the SPL sent to Splunk for this environment and what came back. */
    @GetMapping("/evidence/splunk-diagnose/{envId}")
    public Map<String, Object> diagnose(@PathVariable UUID envId) {
        EnvironmentEntity env = environments.findById(envId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Environment not found: " + envId));
        ApplicationEntity app = applications.findById(env.getApplicationId()).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        return splunk.diagnose(app, env);
    }
}
