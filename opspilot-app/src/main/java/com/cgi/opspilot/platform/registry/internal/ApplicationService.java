package com.cgi.opspilot.platform.registry.internal;

import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.cgi.opspilot.platform.registry.ApplicationLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ApplicationService implements ApplicationLookup {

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
    public ApplicationResponse getApplication(UUID id) {
        return toResponse(findEntityById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ApplicationDetails> findById(UUID id) {
        return applicationRepository.findById(id).map(this::toDetails);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ApplicationDetails> findByName(String name) {
        return applicationRepository.findByName(name).map(this::toDetails);
    }

    private ApplicationEntity findEntityById(UUID id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ApplicationNotFoundException("Application not found: " + id));
    }

    public ApplicationResponse updateApplication(UUID id, ApplicationRequest request) {
        ApplicationEntity application = buildApplication(findEntityById(id).toBuilder(), request);
        return toResponse(applicationRepository.saveAndFlush(application));
    }

    private ApplicationDetails toDetails(ApplicationEntity application) {
        return new ApplicationDetails(application.getId(), application.getName(), application.isEnabled(),
                application.getErrorThreshold(), application.getWindowSeconds());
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
