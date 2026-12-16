package com.cgi.opspilot.platform.knowledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
class OllamaEmbeddingClient implements EmbeddingClient {

    private final KnowledgeProperties config;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    OllamaEmbeddingClient(KnowledgeProperties config, ObjectMapper mapper) {
        this.config = config;
        this.mapper = mapper;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        try {
            String body = mapper.writeValueAsString(Map.of("model", config.getEmbeddingModel(), "input", texts));
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.getEmbeddingUrl() + "/api/embed"))
                    .timeout(Duration.ofSeconds(120))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new EmbeddingException("Ollama returned HTTP " + response.statusCode() + ": "
                        + abbreviate(response.body()) + " (is the model pulled? ollama pull "
                        + config.getEmbeddingModel() + ")");
            }
            JsonNode embeddings = mapper.readTree(response.body()).path("embeddings");
            if (!embeddings.isArray() || embeddings.size() != texts.size()) {
                throw new EmbeddingException("Ollama returned an unexpected number of embeddings");
            }
            List<float[]> vectors = new ArrayList<>();
            for (JsonNode e : embeddings) {
                float[] v = new float[e.size()];
                for (int i = 0; i < v.length; i++) {
                    v[i] = (float) e.get(i).asDouble();
                }
                if (v.length != config.getDimensions()) {
                    throw new EmbeddingException("Model " + config.getEmbeddingModel() + " returns " + v.length
                            + " dimensions but the database column is vector(" + config.getDimensions()
                            + "). Use a matching model or add a migration.");
                }
                vectors.add(v);
            }
            return vectors;
        } catch (EmbeddingException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EmbeddingException("Interrupted while calling Ollama");
        } catch (Exception e) {
            throw new EmbeddingException("Cannot reach Ollama at " + config.getEmbeddingUrl() + ": " + e.getMessage());
        }
    }

    private static String abbreviate(String v) {
        return v == null ? "" : (v.length() <= 200 ? v : v.substring(0, 200) + "...");
    }
}