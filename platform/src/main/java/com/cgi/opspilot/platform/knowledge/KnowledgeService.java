package com.cgi.opspilot.platform.knowledge;

import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class KnowledgeService {

  private static final RowMapper<KnowledgeDocument> MAPPER =
      (rs, i) ->
          new KnowledgeDocument(
              rs.getObject("id", UUID.class),
              rs.getObject("application_id", UUID.class),
              rs.getString("type"),
              rs.getString("title"),
              rs.getString("source_url"),
              rs.getTimestamp("created_at").toInstant(),
              rs.getInt("chunks"));

  private final JdbcTemplate jdbc;
  private final EmbeddingClient embeddings;
  private final KnowledgeProperties config;
  private final TransactionTemplate tx;

  public KnowledgeDocument ingest(
      UUID applicationId, String type, String title, String sourceUrl, String content) {
    List<String> chunks = TextChunker.chunk(content, config.getChunkSize());
    if (chunks.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content has no text");
    }
    List<float[]> vectors = embed(chunks);
    return tx.execute(
        status ->
            saveKnowledgeDocument(applicationId, type, title, sourceUrl, content, chunks, vectors));
  }

  private KnowledgeDocument saveKnowledgeDocument(
      UUID applicationId,
      String type,
      String title,
      String sourceUrl,
      String content,
      List<String> chunks,
      List<float[]> vectors) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO knowledge_documents (id, application_id, type, title, source_url, content) "
            + "VALUES (?, ?, ?, ?, ?, ?)",
        id,
        applicationId,
        type,
        title,
        sourceUrl,
        content);
    for (int i = 0; i < chunks.size(); i++) {
      jdbc.update(
          "INSERT INTO knowledge_chunks (id, document_id, chunk_index, content, embedding) "
              + "VALUES (?, ?, ?, ?, ?::vector)",
          UUID.randomUUID(),
          id,
          i,
          chunks.get(i),
          literal(vectors.get(i)));
    }
    return getKnowledgeDocument(id);
  }

  public List<KnowledgeHit> searchKnowledgeDocument(
      String query, UUID applicationId, Integer topK) {
    int k = Math.min(Math.max(topK == null ? config.getDefaultTopK() : topK, 1), 20);
    String vector = literal(embed(List.of(query)).get(0));
    String filter =
        applicationId == null ? "" : "WHERE d.application_id IS NULL OR d.application_id = ? ";
    String sql =
        "SELECT d.id, d.title, d.type, d.source_url, c.content, "
            + "1 - (c.embedding <=> ?::vector) AS score "
            + "FROM knowledge_chunks c JOIN knowledge_documents d ON d.id = c.document_id "
            + filter
            + "ORDER BY c.embedding <=> ?::vector LIMIT ?";
    Object[] args =
        applicationId == null
            ? new Object[] {vector, vector, k}
            : new Object[] {vector, applicationId, vector, k};
    return jdbc.query(
        sql,
        (rs, i) ->
            new KnowledgeHit(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                rs.getString("type"),
                rs.getString("source_url"),
                rs.getString("content"),
                rs.getDouble("score")),
        args);
  }

  public List<KnowledgeDocument> listKnowledgeDocuments(UUID applicationId) {
    String base =
        "SELECT d.id, d.application_id, d.type, d.title, d.source_url, d.created_at, "
            + "(SELECT count(*) FROM knowledge_chunks c WHERE c.document_id = d.id) AS chunks "
            + "FROM knowledge_documents d ";
    return applicationId == null
        ? jdbc.query(base + "ORDER BY d.created_at DESC", MAPPER)
        : jdbc.query(
            base
                + "WHERE d.application_id = ? OR d.application_id IS NULL ORDER BY d.created_at DESC",
            MAPPER,
            applicationId);
  }

  public KnowledgeDocument getKnowledgeDocument(UUID id) {
    return jdbc
        .query(
            "SELECT d.id, d.application_id, d.type, d.title, d.source_url, d.created_at, "
                + "(SELECT count(*) FROM knowledge_chunks c WHERE c.document_id = d.id) AS chunks "
                + "FROM knowledge_documents d WHERE d.id = ?",
            MAPPER,
            id)
        .stream()
        .findFirst()
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found: " + id));
  }

  public void deleteKnowledgeDocument(UUID id) {
    if (jdbc.update("DELETE FROM knowledge_documents WHERE id = ?", id) == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found: " + id);
    }
  }

  private List<float[]> embed(List<String> texts) {
    try {
      return embeddings.embed(texts);
    } catch (EmbeddingException e) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
  }

  private static String literal(float[] v) {
    StringJoiner j = new StringJoiner(",", "[", "]");
    for (float f : v) {
      j.add(Float.toString(f));
    }
    return j.toString();
  }
}
