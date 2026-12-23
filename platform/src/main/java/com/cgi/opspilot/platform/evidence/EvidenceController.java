package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
@RequestMapping("/api")
public class EvidenceController {

    private final EvidenceRepository repository;
    private final ApplicationRepository applications;
    private final SplunkEvidenceClient splunk;

    @GetMapping("/incidents/{incidentId}/evidence")
    public List<Map<String, Object>> evidence(@PathVariable UUID incidentId) {
        return repository.forIncident(incidentId);
    }

    /** Troubleshooting: shows the SPL sent to Splunk for this application and what came back. */
    @GetMapping("/applications/{applicationId}/evidence/splunk-diagnose")
    public Map<String, Object> diagnose(@PathVariable UUID applicationId) {
        ApplicationEntity app = applications.findById(applicationId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        return splunk.diagnose(app);
    }
}
