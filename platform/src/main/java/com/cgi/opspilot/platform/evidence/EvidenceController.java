package com.cgi.opspilot.platform.evidence;

<<<<<<< HEAD
import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
=======
import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
>>>>>>> main
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/evidences")
public class EvidenceController {

<<<<<<< HEAD
  private final EvidenceRepository evidenceRepository;
  private final ApplicationRepository applications;
  private final SplunkEvidenceClient splunkEvidenceClient;
=======
    private final EvidenceRepository repository;
    private final ApplicationLookup applications;
    private final SplunkEvidenceClient splunk;
>>>>>>> main

  @GetMapping("/incidents/{incidentId}/evidence")
  public List<Map<String, Object>> evidence(@PathVariable UUID incidentId) {
    return evidenceRepository.findIncidenceEvidences(incidentId);
  }

<<<<<<< HEAD
  /** Troubleshooting: shows the SPL sent to Splunk for this application and what came back. */
  @GetMapping("/applications/{applicationId}/evidence/splunk-diagnose")
  public Map<String, Object> diagnose(@PathVariable UUID applicationId) {
    ApplicationEntity app =
        applications
            .findById(applicationId)
            .orElseThrow(
=======
    /** Troubleshooting: shows the SPL sent to Splunk for this application and what came back. */
    @GetMapping("/applications/{applicationId}/evidence/splunk-diagnose")
    public Map<String, Object> diagnose(@PathVariable UUID applicationId) {
        ApplicationDetails app = applications.findById(applicationId).orElseThrow(
>>>>>>> main
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    return splunkEvidenceClient.diagnose(app);
  }
}
