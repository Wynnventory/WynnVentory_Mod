package com.wynnventory.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.wynnventory.api.ApiConfig;
import com.wynnventory.core.WynnventoryMod;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class HttpUtils {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final ObjectMapper MAPPER =
            new ObjectMapper().registerModule(new Jdk8Module()).registerModule(new JavaTimeModule());

    private HttpUtils() {}

    public static CompletableFuture<HttpResponse<String>> sendPostRequest(URI uri, Object payload) {
        WynnventoryMod.logDebug("Sending data to {} endpoint: {}", WynnventoryMod.isBeta() ? "DEV" : "PROD", uri);
        HttpRequest request;
        try {
            WynnventoryMod.logDebug("Sending payload: {}", serialize(payload));
            request = buildPostRequest(uri, payload);
        } catch (Exception e) {
            WynnventoryMod.logError("Failed to create POST request for endpoint '{}': {}", uri, e.getMessage());
            return CompletableFuture.completedFuture(null);
        }

        return send(request);
    }

    public static CompletableFuture<HttpResponse<String>> sendPostRequestWithApiKey(
            URI uri, Object payload, String apiKey) {
        WynnventoryMod.logDebug("Sending data to endpoint: {}", uri);
        HttpRequest request;
        try {
            WynnventoryMod.logDebug("Sending payload: {}", serialize(payload));
            request = request(uri)
                    .header("Content-Type", "application/json")
                    .header("x-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(serialize(payload)))
                    .build();
        } catch (Exception e) {
            WynnventoryMod.logError("Failed to create POST request for endpoint '{}': {}", uri, e.getMessage());
            return CompletableFuture.completedFuture(null);
        }

        return send(request);
    }

    public static CompletableFuture<HttpResponse<String>> sendGetRequest(URI uri) {
        WynnventoryMod.logInfo("Fetching data from {} endpoint: {}", WynnventoryMod.isBeta() ? "DEV" : "PROD", uri);

        HttpRequest request;
        try {
            request =
                    baseRequest(uri).header("Accept", "application/json").GET().build();
        } catch (Exception e) {
            WynnventoryMod.logError("Failed to create GET request for endpoint '{}': {}", uri, e.getMessage());
            return CompletableFuture.completedFuture(null);
        }

        // Status handling is the caller's job: on /api/v2 a 404 is the expected "no data" answer.
        return send(request);
    }

    public static String encode(String name) {
        return URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static URI withQueryParams(URI baseUri, Map<String, ?> params) {
        if (params == null || params.isEmpty()) {
            return baseUri;
        }

        String query = params.entrySet().stream()
                .filter(e -> e.getValue() != null)
                .map(e -> encode(e.getKey()) + "=" + encode(String.valueOf(e.getValue())))
                .collect(Collectors.joining("&"));

        if (query.isEmpty()) {
            return baseUri;
        }

        String base = baseUri.toString();
        return URI.create(base + (base.contains("?") ? "&" : "?") + query);
    }

    static HttpRequest buildPostRequest(URI uri, Object payload) {
        return baseRequest(uri)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(serialize(payload)))
                .build();
    }

    /** Adds the Wynnventory key only for the Wynnventory API, so third parties such as Modrinth never receive it. */
    private static HttpRequest.Builder baseRequest(URI uri) {
        HttpRequest.Builder builder = request(uri);
        if (!ApiConfig.isWynnventoryApi(uri)) return builder;

        return builder.header("Authorization", "Api-Key " + ApiConfig.getWynnventoryApiKey());
    }

    private static HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder().uri(uri).timeout(TIMEOUT);
    }

    private static CompletableFuture<HttpResponse<String>> send(HttpRequest request) {
        return CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String serialize(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            WynnventoryMod.logError("Serialization failed", e);
            return "[]";
        }
    }
}
