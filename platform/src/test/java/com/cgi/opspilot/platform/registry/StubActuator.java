package com.cgi.opspilot.platform.registry;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A tiny real HTTP server standing in for a monitored application's actuator.
 * {@link HealthProbeService} builds its own HTTP client, so a real local server is the honest way to test it.
 * Paths that were not configured answer 404.
 */
final class StubActuator implements AutoCloseable {

    static final String JSON = "application/json";
    static final String TEXT = "text/plain";

    private record Reply(int status, String contentType, String body) {
    }

    private final HttpServer server;
    private final Map<String, Reply> replies = new ConcurrentHashMap<>();

    private StubActuator(HttpServer server) {
        this.server = server;
    }

    static StubActuator start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        StubActuator stub = new StubActuator(server);
        server.createContext("/", stub::handle);
        server.start();
        return stub;
    }

    /** Actuator answering {@code {"status":"UP"}} on /actuator/health. */
    static StubActuator healthy() throws IOException {
        return start().reply("/actuator/health", 200, JSON, "{\"status\":\"UP\"}");
    }

    /** Actuator answering 503 {@code {"status":"DOWN"}} on /actuator/health, like Spring Boot does. */
    static StubActuator down() throws IOException {
        return start().reply("/actuator/health", 503, JSON, "{\"status\":\"DOWN\"}");
    }

    StubActuator reply(String path, int status, String contentType, String body) {
        replies.put(path, new Reply(status, contentType, body));
        return this;
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** A base URL nothing listens on: connecting is refused straight away. */
    static String unusedUrl() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))) {
            return "http://127.0.0.1:" + socket.getLocalPort();
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            Reply reply = replies.getOrDefault(exchange.getRequestURI().getPath(),
                    new Reply(404, TEXT, "not found"));
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", reply.contentType());
            exchange.sendResponseHeaders(reply.status(), bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
