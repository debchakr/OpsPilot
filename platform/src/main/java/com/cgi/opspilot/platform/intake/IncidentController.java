package com.cgi.opspilot.platform.intake;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentRepository incidents;

    public IncidentController(IncidentRepository incidents) {
        this.incidents = incidents;
    }

    @GetMapping
    public List<Incident> list(@RequestParam(required = false) String status,
                               @RequestParam(defaultValue = "50") int limit) {
        return incidents.list(status, Math.min(Math.max(limit, 1), 200));
    }

    @GetMapping("/{id}")
    public Incident get(@PathVariable UUID id) {
        return incidents.find(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found: " + id));
    }

    @PostMapping("/{id}/close")
    public Incident close(@PathVariable UUID id) {
        if (!incidents.close(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Incident is already closed: " + id);
        }
        return get(id);
    }
}
