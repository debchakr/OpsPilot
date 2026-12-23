package com.cgi.opspilot.platform.registry;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;

    public ApplicationResponse createApplication(ApplicationRequest applicationRequest) {
        ApplicationEntity application = buildApplication(ApplicationEntity.builder(), applicationRequest);
        return toResponse(applicationRepository.saveAndFlush(application));
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> findAll() {
        return applicationRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findById(UUID id) {
        return toResponse(findEntityById(id));
    }

    private ApplicationEntity findEntityById(UUID id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ApplicationNotFoundException("Application not found: " + id));
    }

    public ApplicationResponse updateApplication(UUID id, ApplicationRequest request) {
        ApplicationEntity application = buildApplication(findEntityById(id).toBuilder(), request);
        return toResponse(applicationRepository.saveAndFlush(application));
    }

    private ApplicationResponse toResponse(ApplicationEntity application) {
        return ApplicationResponse.builder()
                .id(application.getId())
                .name(application.getName())
                .description(application.getDescription())
                .ownerTeam(application.getOwnerTeam())
                .gitUrl(application.getGitUrl())
                .createdAt(application.getCreatedAt())
                .criticality(application.getCriticality())
                .enabled(application.isEnabled())
                .errorThreshold(application.getErrorThreshold())
                .windowSeconds(application.getWindowSeconds())
                .build();
    }

    private ApplicationEntity buildApplication(ApplicationEntity.ApplicationEntityBuilder builder, ApplicationRequest request) {
        return builder
                .name(request.name())
                .description(request.description())
                .ownerTeam(request.ownerTeam())
                .gitUrl(request.gitUrl())
                .criticality(request.criticality() == null ? "MEDIUM" : request.criticality())
                .enabled(request.enabled() == null || request.enabled())
                .errorThreshold(request.errorThreshold() == null ? 20 : request.errorThreshold())
                .windowSeconds(request.windowSeconds() == null ? 300 : request.windowSeconds())
                .build();
    }

    public void deleteApplication(UUID id) {
        ApplicationEntity applicationEntity = findEntityById(id);
        applicationRepository.delete(applicationEntity);
    }
}
