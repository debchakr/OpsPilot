package com.cgi.opspilot.platform.investigation;

import com.cgi.opspilot.platform.intake.IncidentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents/{incidentId}")
public class InvestigationController {

    private final InvestigationService service;
    private final IncidentRepository incidents;

    public InvestigationController(InvestigationService service, IncidentRepository incidents) {
        this.service = service;
        this.incidents = incidents;
    }

    @GetMapping("/investigation")
    public InvestigationView latest(@PathVariable UUID incidentId) {
        return service.forIncident(incidentId).stream().findFirst().orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No investigation yet for incident " + incidentId));
    }

    @GetMapping("/investigations")
    public List<InvestigationView> all(@PathVariable UUID incidentId) {
        return service.forIncident(incidentId);
    }

    @PostMapping("/investigate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> investigate(@PathVariable UUID incidentId) {
        incidents.find(incidentId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found: " + incidentId));
        service.investigateAsync(incidentId);
        return Map.of("started", true, "incidentId", incidentId,
                "next", "GET /api/incidents/" + incidentId + "/investigation");
    }
}