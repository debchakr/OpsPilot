package com.cgi.opspilot.platform.registry;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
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

@RestController
@RequiredArgsConstructor
@RequestMapping("/applications")
@Tag(name = "Applications", description = "Application resources and monitoring settings")
@ApiResponse(responseCode = "400", description = "Invalid request")
public class ApplicationController {

  private final ApplicationService applicationService;

  @GetMapping
  @Operation(summary = "List applications")
  public List<ApplicationResponse> listAllApplications() {
    return applicationService.findAll();
  }

  @GetMapping("/{applicationId}")
  @Operation(summary = "Get an application")
  @ApiResponse(responseCode = "404", description = "Application not found")
  public ApplicationResponse get(@PathVariable UUID id) {
    return applicationService.getApplication(id);
  public ApplicationResponse findApplication(@PathVariable UUID applicationId) {
    return applicationService.findById(applicationId);
  }

  @PostMapping
  @Operation(summary = "Create an application")
  @ApiResponse(responseCode = "201", description = "Application created")
  @ApiResponse(responseCode = "409", description = "Application name already exists")
  public ResponseEntity<ApplicationResponse> createApplication(
      @Valid @RequestBody ApplicationRequest request) {
    ApplicationResponse application = applicationService.createApplication(request);
    return ResponseEntity.created(URI.create("/applications/" + application.id()))
        .body(application);
  }

  @PutMapping("/{applicationId}")
  @Operation(
      summary = "Replace an application",
      description = "Omitted optional settings are cleared or reset to their defaults.")
  @ApiResponse(responseCode = "404", description = "Application not found")
  @ApiResponse(responseCode = "409", description = "Application name already exists")
  public ApplicationResponse updateApplication(
      @PathVariable UUID applicationId, @Valid @RequestBody ApplicationRequest request) {
    return applicationService.updateApplication(applicationId, request);
  }

  @DeleteMapping("/{applicationId}")
  @Operation(summary = "Delete an application")
  @ApiResponse(responseCode = "204", description = "Application deleted")
  @ApiResponse(responseCode = "404", description = "Application not found")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteApplication(@PathVariable UUID applicationId) {
    applicationService.deleteApplication(applicationId);
  }
}
