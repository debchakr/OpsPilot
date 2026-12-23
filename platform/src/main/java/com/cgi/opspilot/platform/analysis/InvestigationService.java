package com.cgi.opspilot.platform.analysis;

import com.cgi.opspilot.platform.anomaly.MajorAnomalyDetected;
import com.cgi.opspilot.platform.common.ErrorSample;
import com.cgi.opspilot.platform.common.SecretRedactor;
import com.cgi.opspilot.platform.knowledge.KnowledgeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//Builds prompt = current evidence + retrieved context
//Asks insight generator, stores and publishes the result.
@Slf4j
@Service
@RequiredArgsConstructor
class InvestigationService {

    private final InsightGenerator insightGenerator;
    private final KnowledgeService knowledgeService;
    private final SecretRedactor redactor;
    private final InvestigationRepository investigationRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    @ApplicationModuleListener
    void investigateMajorAnomaly(MajorAnomalyDetected majorAnomalyDetected) {
        String evidence = majorAnomalyDetected.stats().stream()
                .flatMap(errorStats -> Stream.concat(
                        Stream.of("[%errorStats] errors in window: %d".formatted(errorStats.source(),
                                errorStats.errorCount())),
                        errorStats.samples().stream().map(
                                errorSample -> "  %errorStats %errorStats".formatted(errorSample.time(), errorSample.message()))
                ))
                .collect(Collectors.joining("\n"));

        String query = majorAnomalyDetected.stats().stream().flatMap(errorStats -> errorStats.samples().stream())
                .limit(5).map(ErrorSample::message).collect(Collectors.joining("\n"));
        if (query.isBlank()) {
            query = "errors and failures in " + majorAnomalyDetected.appName();
        }
        List<String> context = knowledgeService.searchKnowledgeDocument(query, majorAnomalyDetected.applicationId(), )
        List<String> context = knowledgeService.search(majorAnomalyDetected.applicationId(), majorAnomalyDetected.appName(), query, 5);

        String prompt = """
                Application: %s (tenant %s)
                Errors in window: %d (threshold %d)

                CURRENT EVIDENCE:
                %s

                SIMILAR PAST CONTEXT:
                %s
                """.formatted(majorAnomalyDetected.appName(), majorAnomalyDetected.applicationId(), majorAnomalyDetected.errorCount(), majorAnomalyDetected.threshold(), evidence,
                context.isEmpty() ? "(none)" : String.join("\n---\n", context));

        InvestigationResult result = insightGenerator.generate(redactor.redact(prompt));
        String proposed = result.proposedAction() == null ? "NONE" : result.proposedAction().trim().toUpperCase();

        var investigation = new Investigation();
        investigation.setTenantId(majorAnomalyDetected.applicationId());
        investigation.setAppName(majorAnomalyDetected.appName());
        investigation.setTriggerEventId(majorAnomalyDetected.eventId());
        investigation.setAnomalyEventId(majorAnomalyDetected.anomalyEventId());
        investigation.setErrorCount(majorAnomalyDetected.errorCount());
        investigation.setConfidence(result.confidence());
        investigation.setRootCause(result.rootCause());
        investigation.setRecommendedActions(String.join("\n", nullSafe(result.recommendedActions())));
        investigation.setWhereToLookNext(String.join("\n", nullSafe(result.whereToLookNext())));
        investigation.setEvidence(redactor.redact(evidence));
        investigation.setProposedAction(proposed);
        investigation.setModel(insightGenerator.modelName());
        investigationRepository.save(investigation);
        log.info("Investigation {} stored for {} (confidence {}, proposed action {})",
                investigation.getInvestigationId(), majorAnomalyDetected.appName(), result.confidence(), proposed);

        knowledgeService.ingest(majorAnomalyDetected.applicationId(), majorAnomalyDetected.appName(), "incident", investigation.getInvestigationId().toString(),
                "Past incident. Root cause: %s. Actions: %s".formatted(result.rootCause(), investigation.getRecommendedActions()));

        applicationEventPublisher.publishEvent(new InvestigationCompleted(investigation.getInvestigationId(), majorAnomalyDetected.applicationId(), majorAnomalyDetected.appName(), majorAnomalyDetected.errorCount(),
                new InvestigationResult(result.rootCause(), result.confidence(), result.recommendedActions(),
                        result.whereToLookNext(), proposed)));
    }

    private static List<String> nullSafe(List<String> l) {
        return l == null ? List.of() : l;
    }
}
