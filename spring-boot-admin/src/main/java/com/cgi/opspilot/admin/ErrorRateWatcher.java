package com.cgi.opspilot.admin;

import com.fasterxml.jackson.databind.JsonNode;
import de.codecentric.boot.admin.server.domain.entities.Instance;
import de.codecentric.boot.admin.server.domain.entities.InstanceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs inside Spring Boot Admin. Every few minutes it reads each registered app's built-in error counter
 * (/actuator/metrics/logback.events?tag=level:error) and sends the RAW reading to OpsPilot.
 * It decides nothing: OpsPilot's Anomaly Detection compares the reading with the registered threshold.
 */
@Component
public class ErrorRateWatcher {

    private static final Logger log = LoggerFactory.getLogger(ErrorRateWatcher.class);

    private final InstanceRepository instances;
    private final RestClient http = RestClient.create();

    @Value("${opspilot.watcher.enabled:true}") private boolean enabled;
    @Value("${opspilot.watcher.metric-name:logback.events}") private String metricName;
    @Value("${opspilot.watcher.metric-tag:level:error}") private String metricTag;
    @Value("${opspilot.watcher.opspilot-url:http://localhost:8090}") private String opspilotUrl;

    public ErrorRateWatcher(InstanceRepository instances) {
        this.instances = instances;
    }

    @Scheduled(fixedDelayString = "${opspilot.watcher.interval-ms:300000}",
            initialDelayString = "${opspilot.watcher.initial-delay-ms:20000}")
    public void check() {
        if (!enabled) return;
        List<Instance> all = instances.findAll().collectList().block(Duration.ofSeconds(5));
        if (all == null) return;
        Set<String> seen = new HashSet<>();
        for (Instance instance : all) {
            String app = instance.getRegistration().getName();
            if (!seen.add(app)) continue; // one reading per application
            try {
                send(app, instance.getRegistration().getManagementUrl());
            } catch (Exception e) {
                log.warn("Reading for {} not sent: {}", app, e.getMessage());
            }
        }
    }

    private void send(String app, String managementUrl) {
        if (managementUrl == null) return;
        double value = readCount(managementUrl);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("application", app);
        body.put("metric", metricName);
        body.put("value", value);
        body.put("timestamp", Instant.now().toString());
        http.post().uri(opspilotUrl + "/api/events/spring-admin")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve().toBodilessEntity();
        log.info("Sent {}={} for {} to OpsPilot", metricName, value, app);
    }

    /** Total count of the metric; 0 when the app has not published it yet (no error logged since start). */
    private double readCount(String managementUrl) {
        try {
            JsonNode json = http.get()
                    .uri(managementUrl + "/metrics/" + metricName + "?tag=" + metricTag)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
            if (json != null) {
                for (JsonNode m : json.path("measurements")) {
                    if ("COUNT".equals(m.path("statistic").asText())) return m.path("value").asDouble();
                }
            }
            return 0;
        } catch (org.springframework.web.client.HttpClientErrorException.NotFound e) {
            return 0;
        }
    }
}
