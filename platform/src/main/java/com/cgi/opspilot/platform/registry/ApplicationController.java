package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationRepository repository;

    public ApplicationController(ApplicationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<ApplicationEntity> list() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public ApplicationEntity get(@PathVariable UUID id) {
        return find(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationEntity create(@Valid @RequestBody ApplicationRequest request) {
        if (repository.existsByName(request.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Application already exists: " + request.name());
        }
        ApplicationEntity app = new ApplicationEntity();
        apply(app, request);
        return repository.save(app);
    }

    @PutMapping("/{id}")
    public ApplicationEntity update(@PathVariable UUID id, @Valid @RequestBody ApplicationRequest request) {
        ApplicationEntity app = find(id);
        apply(app, request);
        return repository.save(app);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        repository.delete(find(id));
    }

    private ApplicationEntity find(UUID id) {
        return repository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + id));
    }

    private void apply(ApplicationEntity app, ApplicationRequest r) {
        app.setName(r.name());
        app.setDescription(r.description());
        app.setOwnerTeam(r.ownerTeam());
        app.setRunbookUrl(r.runbookUrl());
    }
}
