package com.cgi.opspilot.platform.analysis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvestigationQuery {

    private final InvestigationRepository repository;

    @Transactional(readOnly = true)
    public List<InvestigationResponse> recentInvestigations(String appName, int limit) {
        var page = PageRequest.of(0, Math.max(1, Math.min(limit, 200)));
        var rows = (appName == null || appName.isBlank())
                ? repository.findAllByOrderByCreatedAtDesc(page)
                : repository.findByAppNameOrderByCreatedAtDesc(appName, page);
        return rows.stream().map(InvestigationQuery::viewInvestigation).toList();
    }

    @Transactional(readOnly = true)
    public Optional<InvestigationResponse> getInvestigation(UUID id) {
        return repository.findById(id).map(InvestigationQuery::viewInvestigation);
    }

    private static InvestigationResponse viewInvestigation(Investigation investigation) {
        return new InvestigationResponse(
                investigation.getInvestigationId(),
                investigation.getTenantId(),
                investigation.getAppName(),
                investigation.getErrorCount(),
                investigation.getConfidence(),
                investigation.getRootCause(),
                splitStringLines(investigation.getRecommendedActions()),
                splitStringLines(investigation.getWhereToLookNext()),
                investigation.getProposedAction(),
                investigation.getEvidence(),
                investigation.getAnomalyEventId(),
                investigation.getModel(),
                investigation.getCreatedAt());
    }

    private static List<String> splitStringLines(String text) {
        return text == null || text.isBlank() ? List.of() : Arrays.asList(text.split("\n"));
    }
}
