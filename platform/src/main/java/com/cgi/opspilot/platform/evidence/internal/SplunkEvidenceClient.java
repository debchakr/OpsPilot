package com.cgi.opspilot.platform.evidence.internal;

import com.cgi.opspilot.platform.registry.ApplicationDetails;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class SplunkEvidenceClient {

    private static final int ERROR_SAMPLE_LENGTH = 500;
    private static final int HTTP_ERROR_SAMPLE_LENGTH = 200;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration CONNECTION_TIMEOUT = Duration.ofSeconds(5);
    private static final long SEARCH_END_PADDING_SECONDS = 60;

    private final SplunkProperties splunkProperties;
    private final ObjectMapper objectMapper;
    private final SensitiveDataMasker sensitiveDataMasker;
    private HttpClient httpClient;

    @PostConstruct
    void initializeClient() {
        httpClient = buildHttpClient(splunkProperties.isInsecureTls());
        if (splunkProperties.isInsecureTls()) {
            log.warn("Splunk TLS verification is DISABLED (opspilot.splunk.insecure-tls). Local development only.");
        }
    }

    public boolean isEnabled() {
        return splunkProperties.isEnabled();
    }

    public List<ErrorGroup> findErrorGroups(ApplicationDetails application, Instant windowFrom, Instant windowTo) {
        String responseBody = executeSearch(buildErrorGroupSearch(application), windowFrom, windowTo);
        return parseErrorGroups(responseBody);
    }

    private String buildErrorGroupSearch(ApplicationDetails application) {
        String applicationLogSearch = "search index=" + splunkProperties.getIndex()
                + " source=\"*" + application.name() + ".log\"";
        return applicationLogSearch
                + " | rex field=_raw \"\\sERROR\\s+\\d+\\s+---\\s+(?:\\[[^\\]]*\\]\\s+)+(?<logger>\\S+)\\s*:\\s+(?<msg>.*)\""
                + " | where isnotnull(msg)"
                + " | eval msg=substr(replace(msg,\"\\d+\",\"<n>\"),1,200)"
                + " | stats count min(_time) as first_seen max(_time) as last_seen first(_raw) as sample by logger, msg"
                + " | sort - count | head " + splunkProperties.getMaxGroups();
    }

    private List<ErrorGroup> parseErrorGroups(String responseBody) {
        List<ErrorGroup> errorGroups = new ArrayList<>();
        for (String responseLine : responseBody.split("\\R")) {
            if (responseLine.isBlank()) {
                continue;
            }
            try {
                JsonNode searchResult = objectMapper.readTree(responseLine).get("result");
                if (searchResult == null || searchResult.get("msg") == null) {
                    continue;
                }
                errorGroups.add(toErrorGroup(searchResult));
            } catch (JacksonException | NumberFormatException exception) {
                throw new SplunkEvidenceException("Cannot parse Splunk error groups: " + exception.getMessage(), exception);
            }
        }
        return errorGroups;
    }

    private ErrorGroup toErrorGroup(JsonNode searchResult) {
        long errorCount = searchResult.hasNonNull("count") ? Long.parseLong(searchResult.get("count").asString()) : 0;
        return new ErrorGroup(
                readText(searchResult, "logger"),
                sensitiveDataMasker.mask(readText(searchResult, "msg")),
                errorCount,
                formatEpochSeconds(readText(searchResult, "first_seen")),
                formatEpochSeconds(readText(searchResult, "last_seen")),
                sensitiveDataMasker.mask(abbreviate(readText(searchResult, "sample"), ERROR_SAMPLE_LENGTH)));
    }

    private String executeSearch(String search, Instant windowFrom, Instant windowTo) {
        HttpRequest request = buildSearchRequest(search, windowFrom, windowTo);
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SplunkEvidenceException("Interrupted while calling Splunk", exception);
        } catch (IOException exception) {
            throw new SplunkEvidenceException(
                    "Cannot reach Splunk at " + splunkProperties.getBaseUrl() + ": " + exception.getMessage(), exception);
        }
        if (response.statusCode() != 200) {
            throw new SplunkEvidenceException("Splunk returned HTTP " + response.statusCode()
                    + ": " + abbreviate(response.body(), HTTP_ERROR_SAMPLE_LENGTH));
        }
        return response.body();
    }

    private HttpRequest buildSearchRequest(String search, Instant windowFrom, Instant windowTo) {
        String encodedSearch = URLEncoder.encode(search, StandardCharsets.UTF_8);
        String requestBody = "search=" + encodedSearch + "&output_mode=json"
                + "&earliest_time=" + windowFrom.getEpochSecond()
                + "&latest_time=" + (windowTo.getEpochSecond() + SEARCH_END_PADDING_SECONDS);
        String credentials = splunkProperties.getUsername() + ":" + splunkProperties.getPassword();
        return HttpRequest.newBuilder(URI.create(splunkProperties.getBaseUrl() + "/services/search/jobs/export"))
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Basic "
                        + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8)))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();
    }

    private static String readText(JsonNode node, String fieldName) {
        JsonNode fieldValue = node.get(fieldName);
        return fieldValue == null || fieldValue.isNull() ? "" : fieldValue.asString();
    }

    private static String formatEpochSeconds(String epochSeconds) {
        if (epochSeconds.isEmpty()) {
            return "";
        }
        try {
            return Instant.ofEpochMilli((long) (Double.parseDouble(epochSeconds) * 1000)).toString();
        } catch (NumberFormatException | DateTimeException exception) {
            log.warn("Cannot format Splunk timestamp '{}': {}", epochSeconds, exception.getMessage());
            return epochSeconds;
        }
    }

    private static String abbreviate(String text, int maximumLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maximumLength ? text : text.substring(0, maximumLength) + "...";
    }

    private static HttpClient buildHttpClient(boolean insecureTlsEnabled) {
        HttpClient.Builder httpClientBuilder = HttpClient.newBuilder().connectTimeout(CONNECTION_TIMEOUT);
        if (insecureTlsEnabled) {
            try {
                TrustManager[] trustAllCertificates = {new X509ExtendedTrustManager() {
                    @Override public void checkClientTrusted(X509Certificate[] certificateChain, String authenticationType) { }
                    @Override public void checkServerTrusted(X509Certificate[] certificateChain, String authenticationType) { }
                    @Override public void checkClientTrusted(X509Certificate[] certificateChain, String authenticationType, Socket socket) { }
                    @Override public void checkServerTrusted(X509Certificate[] certificateChain, String authenticationType, Socket socket) { }
                    @Override public void checkClientTrusted(X509Certificate[] certificateChain, String authenticationType, SSLEngine sslEngine) { }
                    @Override public void checkServerTrusted(X509Certificate[] certificateChain, String authenticationType, SSLEngine sslEngine) { }
                    @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                }};
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, trustAllCertificates, new SecureRandom());
                SSLParameters sslParameters = new SSLParameters();
                sslParameters.setEndpointIdentificationAlgorithm("");
                httpClientBuilder.sslContext(sslContext).sslParameters(sslParameters);
            } catch (GeneralSecurityException exception) {
                throw new IllegalStateException("Cannot build insecure TLS context", exception);
            }
        }
        return httpClientBuilder.build();
    }
}
