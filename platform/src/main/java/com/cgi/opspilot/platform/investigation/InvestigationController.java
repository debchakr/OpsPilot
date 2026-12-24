package com.cgi.opspilot.platform.investigation;

import com.cgi.opspilot.platform.intake.IncidentRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/incidents/{incidentId}")
public class InvestigationController {

  private final InvestigationService investigationService;
  private final IncidentRepository incidentRepository;

  @GetMapping("/latestInvestigation")
  public InvestigationView latestInvestigations(@PathVariable UUID incidentId) {
    return investigationService.findAllInvestigationsByIncidentIdDesc(incidentId).stream()
        .findFirst()
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No investigation yet for incident " + incidentId));
  }

  @GetMapping("/investigations")
  public List<InvestigationView> AllInvestigations(@PathVariable UUID incidentId) {
    return investigationService.findAllInvestigationsByIncidentIdDesc(incidentId);
  }

  @PostMapping("/investigate")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public Map<String, Object> investigateIncident(@PathVariable UUID incidentId) {
    incidentRepository
        .findIncidentByIncidentId(incidentId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Incident not found: " + incidentId));
    investigationService.investigateAsync(incidentId);
    return Map.of(
        "started",
        true,
        "incidentId",
        incidentId,
        "next",
        "GET //incidents/" + incidentId + "/investigation");
  }
}
