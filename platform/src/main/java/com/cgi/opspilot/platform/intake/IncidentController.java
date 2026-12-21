package com.cgi.opspilot.platform.intake;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/incidents")
@Slf4j
public class IncidentController {

    private final IncidentRepository incidentRepository;

    @GetMapping("/allIncidents")
    public List<Incident> listAllIncidents(@RequestParam(required = false) String status,
                               @RequestParam(defaultValue = "50") int limit) {
        return incidentRepository.listAllIncidentsByStatusAndLimit(status, Math.min(Math.max(limit, 1), 200));
    }

    @GetMapping("/{incidentId}")
    public Incident searchIncident(@PathVariable UUID incidentId) {
        return incidentRepository.searchIncident(incidentId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found: " + incidentId));
    }

    @PostMapping("/{incidentId}")
    public Incident closeIncident(@PathVariable UUID incidentId) {
        if (!incidentRepository.closeIncident(incidentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Incident is already closed: " + incidentId);
        }
        return searchIncident(incidentId);
    }

    @GetMapping("/{incidentId}")
    public List<Map<String, Object>> getIncidenceEvidence(@PathVariable UUID incidentId) {
        return incidentRepository.findIncidenceEvidences(incidentId);
    }
}
