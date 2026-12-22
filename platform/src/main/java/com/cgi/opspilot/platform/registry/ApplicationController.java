package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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

@RestController
@RequiredArgsConstructor
@RequestMapping("/applications")
public class ApplicationController {

  private final ApplicationRepository repository;

  @GetMapping
  public List<ApplicationEntity> listAllApplications() {
    return repository.findAll();
  }

  @GetMapping("/{applicationId}")
  public ApplicationEntity findApplication(@PathVariable UUID applicationId) {
    return findApplicationByAppId(applicationId);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApplicationEntity createApplication(@Valid @RequestBody ApplicationRequest request) {
    if (repository.existsByName(request.name())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Application already exists: " + request.name());
    }
    ApplicationEntity app = new ApplicationEntity();
    apply(app, request);
    return repository.save(app);
  }

  @PutMapping("/{applicationId}")
  public ApplicationEntity updateApplication(
      @PathVariable UUID applicationId, @Valid @RequestBody ApplicationRequest request) {
    ApplicationEntity app = findApplicationByAppId(applicationId);
    apply(app, request);
    return repository.save(app);
  }

  @DeleteMapping("/{applicationId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteApplication(@PathVariable UUID applicationId) {
    repository.delete(findApplicationByAppId(applicationId));
  }

  private ApplicationEntity findApplicationByAppId(UUID applicationId) {
    return repository
        .findById(applicationId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Application not found: " + applicationId));
  }

  private void apply(ApplicationEntity applicationEntity, ApplicationRequest r) {
    applicationEntity.setName(r.name());
    applicationEntity.setDescription(r.description());
    applicationEntity.setOwnerTeam(r.ownerTeam());
    applicationEntity.setRunbookUrl(r.runbookUrl());
  }
}
