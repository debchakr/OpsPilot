package com.cgi.opspilot.platform.registry;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

/**
 * Agentless health probe: calls the actuator health endpoint of a registered environment.
 * This is the seed of the Data Collection layer built in Step 3.
 */
@Service
public class HealthProbeService {

    private final RestClient client = createClient();

    private static RestClient createClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        return RestClient.builder().requestFactory(factory).build();
    }

    public ProbeResult probe(EnvironmentEntity env) {
        return probe(env, env.getHealthPath());
    }

    /** Same call against any path of the environment (used to test the metrics endpoint). */
    public ProbeResult probe(EnvironmentEntity env, String path) {
        String url = env.getBaseUrl() + path;
        long start = System.nanoTime();
        try {
            String raw = client.get().uri(url).retrieve().body(String.class);
            String status = "UP";
            if (raw != null && raw.trim().startsWith("{")) {
                Map<?, ?> body = new com.fasterxml.jackson.databind.ObjectMapper().readValue(raw, Map.class);
                status = String.valueOf(body.get("status"));
            }
            return new ProbeResult(url, status, elapsedMs(start), null);
        } catch (RestClientResponseException e) {
            // Actuator answers 503 when a component is DOWN
            return new ProbeResult(url, "DOWN", elapsedMs(start), "HTTP " + e.getStatusCode().value());
        } catch (Exception e) {
            return new ProbeResult(url, "UNREACHABLE", elapsedMs(start), e.getMessage());
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    public record ProbeResult(String url, String status, long responseTimeMs, String error) {
    }
}
