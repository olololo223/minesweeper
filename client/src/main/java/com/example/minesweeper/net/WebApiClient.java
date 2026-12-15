package com.example.minesweeper.net;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Клиент REST API web-сервера (Spring Boot, порт 8080).
 *
 * Используется для регистрации, входа и отправки результатов одиночных
 * матчей. Мультиплеер по-прежнему идёт через Netty.
 */
public class WebApiClient {

    /** Результат входа/регистрации. */
    public record AuthResult(String token, long userId, String username, long expiresIn) {}

    /** Результат сохранения матча. */
    public record MatchResult(Integer bestTimeSeconds, Integer rank) {}

    /** Ошибка API с HTTP-статусом и сообщением сервера. */
    public static class ApiException extends Exception {
        private final int status;

        public ApiException(int status, String message) {
            super(message);
            this.status = status;
        }

        public int getStatus() {
            return status;
        }
    }

    private final String baseUrl;
    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();

    public WebApiClient(String baseUrl) {
        String url = baseUrl == null || baseUrl.isBlank()
                ? "http://localhost:8080"
                : baseUrl.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        this.baseUrl = url;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    // ============ AUTH ============

    public AuthResult register(String username, String password)
            throws ApiException, Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("username", username)
                .put("password", password);
        return authResult(post("/auth/register", body, null));
    }

    public AuthResult login(String username, String password)
            throws ApiException, Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("username", username)
                .put("password", password);
        return authResult(post("/auth/login", body, null));
    }

    // ============ МАТЧИ ============

    public MatchResult submitMatchResult(String token,
                                         String difficulty,
                                         String mode,
                                         int durationSeconds,
                                         boolean win) throws ApiException, Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("difficulty", difficulty)
                .put("mode", mode)
                .put("durationSeconds", durationSeconds)
                .put("win", win);

        JsonNode response = post("/matches/result", body, token);
        return new MatchResult(
                response.hasNonNull("bestTimeSeconds")
                        ? response.get("bestTimeSeconds").asInt() : null,
                response.hasNonNull("rank")
                        ? response.get("rank").asInt() : null);
    }

    // ============ ЧТЕНИЕ ============

    public JsonNode getLeaderboard(String token,
                                   String difficulty,
                                   String mode,
                                   int limit) throws ApiException, Exception {
        String path = "/leaderboard?difficulty=" + difficulty
                + "&mode=" + mode + "&limit=" + limit;
        return get(path, token);
    }

    public JsonNode getUserStats(String token, long userId)
            throws ApiException, Exception {
        return get("/users/" + userId + "/stats", token);
    }

    public JsonNode getMe(String token) throws ApiException, Exception {
        return get("/users/me", token);
    }

    // ============ ВНУТРЕННЕЕ ============

    private AuthResult authResult(JsonNode node) {
        JsonNode user = node.path("user");
        return new AuthResult(
                node.path("token").asText(),
                user.path("id").asLong(),
                user.path("username").asText(),
                node.path("expiresIn").asLong());
    }

    private JsonNode post(String path, Object body, String token)
            throws ApiException, Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(body)));
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        return send(builder.build());
    }

    private JsonNode get(String path, String token) throws ApiException, Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET();
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        return send(builder.build());
    }

    private JsonNode send(HttpRequest request) throws ApiException, Exception {
        HttpResponse<String> response = http.send(
                request, HttpResponse.BodyHandlers.ofString());

        String text = response.body();
        JsonNode node = null;
        if (text != null && !text.isBlank()) {
            try {
                node = mapper.readTree(text);
            } catch (Exception ignored) {
                // Не JSON — покажем текст как есть.
            }
        }

        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return node == null ? mapper.createObjectNode() : node;
        }

        String message = node != null && node.hasNonNull("message")
                ? node.get("message").asText()
                : (text == null || text.isBlank() ? "HTTP " + status : text);
        throw new ApiException(status, message);
    }
}
