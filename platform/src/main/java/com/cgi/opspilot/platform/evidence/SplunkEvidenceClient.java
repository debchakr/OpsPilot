package com.cgi.opspilot.platform.evidence;

import com.cgi.opspilot.platform.registry.ApplicationEntity;
import com.cgi.opspilot.platform.registry.EnvironmentEntity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Asks Splunk for grouped error counts (not raw logs) through the REST export API
 * ({@code POST /services/search/jobs/export}, port 8089). Read only.
 */
@Component
public class SplunkEvidenceClient {

    private static final Logger log = LoggerFactory.getLogger(SplunkEvidenceClient.class);

    private final SplunkProperties config;
    private final ObjectMapper mapper;
    private final SensitiveDataMasker masker;
    private final HttpClient http;

    public SplunkEvidenceClient(SplunkProperties config, ObjectMapper mapper, SensitiveDataMasker masker) {
        this.config = config;
        this.mapper = mapper;
        this.masker = masker;
        this.http = buildClient(config.isInsecureTls());
        if (config.isInsecureTls()) {
            log.warn("Splunk TLS verification is DISABLED (opspilot.splunk.insecure-tls). Local development only.");
        }
    }

    public boolean enabled() {
        return config.isEnabled();
    }

    /** Top error groups for the application in the window, masked. */
    public List<ErrorGroup> errorGroups(ApplicationEntity app, EnvironmentEntity env, Instant from, Instant to) {
        String body = run(groupSearch(app, env), from, to);
        return parse(body);
    }

    /** For troubleshooting: the SPL that is sent, and what Splunk answers over the last 24 hours. */
    public Map<String, Object> diagnose(ApplicationEntity app, EnvironmentEntity env) {
        Map<String, Object> out = new LinkedHashMap<>();
        Instant to = Instant.now();
        Instant from = to.minus(Duration.ofHours(24));
        String search = groupSearch(app, env);
        out.put("index", config.getIndex());
        out.put("search", search);
        try {
            String body = run(search, from, to);
            out.put("groupsFound", parse(body).size());
            out.put("rawSample", abbreviate(body, 1500));
        } catch (Exception e) {
            out.put("searchError", e.getMessage());
        }
        String discovery = "search index=* source=*" + app.getName() + "* | head 3 | fields _time, index, source, sourcetype";
        out.put("discoverySearch", discovery);
        try {
            out.put("discoveryRawSample", abbreviate(run(discovery, from, to), 1500));
        } catch (Exception e) {
            out.put("discoveryError", e.getMessage());
        }
        return out;
    }

    String groupSearch(ApplicationEntity app, EnvironmentEntity env) {
        String base = env.getLogSearch() != null && !env.getLogSearch().isBlank()
                ? env.getLogSearch().trim()
                : "search index=" + config.getIndex() + " source=\"*" + app.getName() + ".log\"";
        // Spring Boot log line: "2026-01-01 10:00:00.000 ERROR 123 --- [thread] c.x.Logger : message"
        return base
                + " | rex field=_raw \"\\sERROR\\s+\\d+\\s+---\\s+(?:\\[[^\\]]*\\]\\s+)+(?<logger>\\S+)\\s*:\\s+(?<msg>.*)\""
                + " | where isnotnull(msg)"
                + " | eval msg=substr(replace(msg,\"\\d+\",\"<n>\"),1,200)"
                + " | stats count min(_time) as first_seen max(_time) as last_seen first(_raw) as sample by logger, msg"
                + " | sort - count | head " + config.getMaxGroups();
    }

    private List<ErrorGroup> parse(String body) {
        List<ErrorGroup> groups = new ArrayList<>();
        for (String line : body.split("\\R")) {
            if (line.isBlank()) {
                continue;
            }
            try {
                JsonNode r = mapper.readTree(line).get("result");
                if (r == null || r.get("msg") == null) {
                    continue;
                }
                groups.add(new ErrorGroup(
                        text(r, "logger"),
                        masker.mask(text(r, "msg")),
                        r.hasNonNull("count") ? Long.parseLong(r.get("count").asText()) : 0,
                        iso(text(r, "first_seen")), iso(text(r, "last_seen")),
                        masker.mask(abbreviate(text(r, "sample"), 500))));
            } catch (Exception e) {
                log.debug("Skipping unreadable Splunk line: {}", e.getMessage());
            }
        }
        return groups;
    }

    private String run(String search, Instant from, Instant to) {
        String form = "search=" + enc(search) + "&output_mode=json"
                + "&earliest_time=" + from.getEpochSecond()
                + "&latest_time=" + (to.getEpochSecond() + 60);
        String credentials = config.getUsername() + ":" + config.getPassword();
        HttpRequest request = HttpRequest.newBuilder(URI.create(config.getBaseUrl() + "/services/search/jobs/export"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Basic "
                        + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling Splunk", e);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot reach Splunk at " + config.getBaseUrl() + ": " + e.getMessage(), e);
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Splunk returned HTTP " + response.statusCode()
                    + ": " + abbreviate(response.body(), 200));
        }
        return response.body();
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? "" : v.asText();
    }

    static String iso(String epochSeconds) {
        try {
            return Instant.ofEpochMilli((long) (Double.parseDouble(epochSeconds) * 1000)).toString();
        } catch (Exception e) {
            return epochSeconds;
        }
    }

    private static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }

    private static String abbreviate(String v, int max) {
        if (v == null) {
            return "";
        }
        return v.length() <= max ? v : v.substring(0, max) + "...";
    }

    private static HttpClient buildClient(boolean insecure) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5));
        if (insecure) {
            try {
                TrustManager[] trustAll = {new X509ExtendedTrustManager() {
                    @Override public void checkClientTrusted(X509Certificate[] c, String a) { }
                    @Override public void checkServerTrusted(X509Certificate[] c, String a) { }
                    @Override public void checkClientTrusted(X509Certificate[] c, String a, Socket s) { }
                    @Override public void checkServerTrusted(X509Certificate[] c, String a, Socket s) { }
                    @Override public void checkClientTrusted(X509Certificate[] c, String a, SSLEngine e) { }
                    @Override public void checkServerTrusted(X509Certificate[] c, String a, SSLEngine e) { }
                    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                }};
                SSLContext context = SSLContext.getInstance("TLS");
                context.init(null, trustAll, new SecureRandom());
                SSLParameters parameters = new SSLParameters();
                parameters.setEndpointIdentificationAlgorithm("");
                builder.sslContext(context).sslParameters(parameters);
            } catch (Exception e) {
                throw new IllegalStateException("Cannot build insecure TLS context", e);
            }
        }
        return builder.build();
    }
}
