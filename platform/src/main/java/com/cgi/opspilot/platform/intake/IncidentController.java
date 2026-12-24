package com.cgi.opspilot.platform.intake;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/incidents")
public class IncidentController {

  private final IncidentRepository incidentRepository;

  @GetMapping
  public List<Incident> listAllIncidents(
      @RequestParam(required = false) String status, @RequestParam(defaultValue = "50") int limit) {
    return incidentRepository.listAllIncidentsByStatusAndLimit(
        status, Math.min(Math.max(limit, 1), 200));
  }

  @GetMapping("/{incidentId}")
  public Incident searchIncident(@PathVariable UUID incidentId) {
    return incidentRepository
        .findIncidentByIncidentId(incidentId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Incident not found: " + incidentId));
  }

  @PutMapping("/{incidentId}")
  public Incident closeIncident(@PathVariable UUID incidentId) {
    if (!incidentRepository.updateIncidentClose(incidentId)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Incident is already closed: " + incidentId);
    }
    return searchIncident(incidentId);
  }

  @GetMapping("/{incidentId}/evidences")
  public List<Map<String, Object>> getIncidenceEvidences(@PathVariable UUID incidentId) {
    return incidentRepository.findIncidenceEvidences(incidentId);
  }
}
