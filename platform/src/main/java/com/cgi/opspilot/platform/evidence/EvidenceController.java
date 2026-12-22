package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.ApplicationRepository;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.cgi.opspilot.platform.registry.EnvironmentRepository;
import java.util.Map;
import java.util.UUID;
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

  private final EvidenceRepository evidenceRepository;
  private final ApplicationRepository applicationRepository;
  private final EnvironmentRepository environmentRepository;
  private final SplunkEvidenceClient splunk;

  @GetMapping("/splunk-diagnose/{envId}")
  public Map<String, Object> diagnose(@PathVariable UUID envId) {
    EnvironmentEntity env =
        environmentRepository
            .findById(envId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Environment not found: " + envId));
    ApplicationEntity app =
        applicationRepository
            .findById(env.getApplicationId())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    return splunk.diagnose(app, env);
  }
}
