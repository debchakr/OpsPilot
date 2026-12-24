package com.cgi.opspilot.platform.knowledge;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/knowledge")
public class KnowledgeController {

  public record DocumentRequest(
      UUID applicationId,
      @NotBlank
          @Pattern(
              regexp = "RUNBOOK|POSTMORTEM|NOTE",
              message = "must be RUNBOOK, POSTMORTEM or NOTE")
          String type,
      @NotBlank @Size(max = 200) String title,
      @Size(max = 500) String sourceUrl,
      @NotBlank @Size(max = 200_000) String content) {}

  public record SearchRequest(
      @NotBlank @Size(max = 2000) String query, UUID applicationId, Integer topK) {}

  private final KnowledgeService service;

  @PostMapping("/documents")
  @ResponseStatus(HttpStatus.CREATED)
  public KnowledgeDocument add(@Valid @RequestBody DocumentRequest r) {
    return service.ingest(r.applicationId(), r.type(), r.title(), r.sourceUrl(), r.content());
  }

  @GetMapping("/documents")
  public List<KnowledgeDocument> list(@RequestParam(required = false) UUID applicationId) {
    return service.listKnowledgeDocuments(applicationId);
  }

  @GetMapping("/documents/{documentId}")
  public KnowledgeDocument get(@PathVariable UUID documentId) {
    return service.getKnowledgeDocument(documentId);
  }

  @DeleteMapping("/documents/{documentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable UUID documentId) {
    service.deleteKnowledgeDocument(documentId);
  }

  @GetMapping("/document/")
  public List<KnowledgeHit> search(@Valid @RequestBody SearchRequest r) {
    return service.searchKnowledgeDocument(r.query(), r.applicationId(), r.topK());
  }
}
