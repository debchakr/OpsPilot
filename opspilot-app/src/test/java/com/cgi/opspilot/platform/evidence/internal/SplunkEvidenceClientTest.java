package com.cgi.opspilot.platform.evidence.internal;

import com.cgi.opspilot.platform.registry.ApplicationDetails;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplunkEvidenceClientTest {

    private final ApplicationDetails application = new ApplicationDetails(UUID.randomUUID(), "orders", true, 3, 120);
    private final Instant windowFrom = Instant.parse("2026-01-01T10:00:00Z");
    private final Instant windowTo = windowFrom.plusSeconds(120);
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private HttpServer splunkServer;
    private SplunkEvidenceClient splunkEvidenceClient;
    private String responseBody = "";
    private int responseStatus = 200;

    @BeforeEach
    void setUp() throws IOException {
        splunkServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        splunkServer.createContext("/services/search/jobs/export", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] responseBytes = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(responseStatus, responseBytes.length);
            exchange.getResponseBody().write(responseBytes);
            exchange.close();
        });
        splunkServer.start();
        SplunkProperties splunkProperties = new SplunkProperties();
        splunkProperties.setBaseUrl("http://127.0.0.1:" + splunkServer.getAddress().getPort());
        splunkEvidenceClient = new SplunkEvidenceClient(splunkProperties, new ObjectMapper(), new SensitiveDataMasker());
        splunkEvidenceClient.initializeClient();
    }

    @AfterEach
    void tearDown() {
        splunkServer.stop(0);
    }

    @Test
    void searchPreservesItsWindowAndReturnsMaskedErrorGroups() {
        responseBody = """
                {"preview":false}

                {"result":{"logger":"orders","msg":"password=secret123 user=test@example.com","count":"3","first_seen":"1767261600","last_seen":"1767261720","sample":"host 192.168.1.10 token=abcdef123"}}
                """;

        assertThat(splunkEvidenceClient.findErrorGroups(application, windowFrom, windowTo))
                .containsExactly(new ErrorGroup("orders", "password=[MASKED] user=[EMAIL]", 3,
                        windowFrom.toString(), windowTo.toString(), "host [IP] token=[MASKED]"));
        assertThat(URLDecoder.decode(requestBody.get(), StandardCharsets.UTF_8))
                .contains("search=search index=main source=\"*orders.log\"")
                .contains("| sort - count | head 20")
                .contains("&output_mode=json&earliest_time=" + windowFrom.getEpochSecond())
                .contains("&latest_time=" + (windowTo.getEpochSecond() + 60));
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{\"result\":{\"msg\":\"failure\",\"count\":\"not a number\"}}"})
    void malformedResultsFailCollectionInsteadOfReturningPartialEvidence(String malformedResult) {
        responseBody = "{\"result\":{\"msg\":\"valid\",\"count\":\"1\"}}\n" + malformedResult;

        assertThatThrownBy(() -> splunkEvidenceClient.findErrorGroups(application, windowFrom, windowTo))
                .isInstanceOf(SplunkEvidenceException.class)
                .hasMessageContaining("Cannot parse Splunk error groups");
    }

    @Test
    void unsuccessfulHttpResponseIsReportedAsASourceFailure() {
        responseStatus = 503;
        responseBody = "unavailable";

        assertThatThrownBy(() -> splunkEvidenceClient.findErrorGroups(application, windowFrom, windowTo))
                .isInstanceOf(SplunkEvidenceException.class)
                .hasMessage("Splunk returned HTTP 503: unavailable");
    }

}
