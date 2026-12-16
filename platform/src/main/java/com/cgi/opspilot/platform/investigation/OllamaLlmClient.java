package com.cgi.opspilot.platform.investigation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
class OllamaLlmClient implements LlmClient {

    private final InvestigationProperties config;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    OllamaLlmClient(InvestigationProperties config, ObjectMapper mapper) {
        this.config = config;
        this.mapper = mapper;
    }

    @Override
    public String modelName() {
        return config.getModel();
    }

    @Override
    public String chatJson(String system, String user) {
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "model", config.getModel(),
                    "stream", false,
                    "format", "json",
                    "options", Map.of("temperature", 0.1),
                    "messages", List.of(
                            Map.of("role", "system", "content", system),
                            Map.of("role", "user", "content", user))));
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.getUrl() + "/api/chat"))
                    .timeout(Duration.ofSeconds(config.getTimeoutSeconds()))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new LlmException("Ollama returned HTTP " + response.statusCode() + ": "
                        + abbreviate(response.body()) + " (is the model pulled? ollama pull " + config.getModel() + ")");
            }
            JsonNode content = mapper.readTree(response.body()).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw new LlmException("Ollama returned an empty answer");
            }
            return content.asText();
        } catch (LlmException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("Interrupted while calling Ollama");
        } catch (Exception e) {
            throw new LlmException("Cannot get an answer from Ollama at " + config.getUrl() + ": " + e.getMessage());
        }
    }

    private static String abbreviate(String v) {
        return v == null ? "" : (v.length() <= 200 ? v : v.substring(0, 200) + "...");
    }
}