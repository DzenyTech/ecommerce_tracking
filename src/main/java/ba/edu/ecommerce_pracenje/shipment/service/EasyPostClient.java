package ba.edu.ecommerce_pracenje.shipment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Component
public class EasyPostClient {
    private static final Logger logger = LoggerFactory.getLogger(EasyPostClient.class);

    private final HttpClient client;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final String authorization;
    private final boolean configured;

    public EasyPostClient(
            @Value("${easypost.api-key:}") String key,
            @Value("${easypost.base-url:https://api.easypost.com/v2}") String url,
            ObjectMapper objectMapper) {
        this.configured = key != null && !key.isBlank();
        this.baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
        this.objectMapper = objectMapper;
        this.client = HttpClient.newHttpClient();
        this.authorization = configured
                ? "Basic " + Base64.getEncoder().encodeToString(
                        (key + ":").getBytes(StandardCharsets.UTF_8))
                : null;
    }

    public JsonNode createShipment(Map<String, Object> payload) {
        requireKey();
        return postJson("/shipments", Map.of("shipment", payload));
    }

    public JsonNode buy(String id, String rateId) {
        requireKey();
        return postJson("/shipments/" + id + "/buy", Map.of("rate", Map.of("id", rateId)));
    }

    public JsonNode retrieve(String id) {
        requireKey();
        HttpRequest request = requestBuilder("/shipments/" + id).GET().build();
        return send(request);
    }

    public JsonNode createTracker(String trackingCode, String carrier) {
        requireKey();
        return postJson("/trackers", Map.of("tracker", Map.of(
                "tracking_code", trackingCode,
                "carrier", carrier)));
    }

    private JsonNode postJson(String path, Map<String, Object> payload) {
        String json = objectMapper.writeValueAsString(payload);
        logger.info("EasyPost request JSON: {}", json);
        HttpRequest request = requestBuilder(path)
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return send(request);
    }

    private JsonNode send(HttpRequest request) {
        try {
            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                logger.error("EasyPost response HTTP {}: {}", response.statusCode(), response.body());
                throw new RestClientResponseException(
                        "EasyPost returned HTTP " + response.statusCode(),
                        response.statusCode(),
                        "HTTP " + response.statusCode(),
                        HttpHeaders.EMPTY,
                        response.body().getBytes(StandardCharsets.UTF_8),
                        StandardCharsets.UTF_8);
            }
            return objectMapper.readTree(response.body());
        } catch (IOException exception) {
            throw new RestClientException("Could not communicate with EasyPost.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RestClientException("EasyPost request was interrupted.", exception);
        }
    }

    private HttpRequest.Builder requestBuilder(String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Accept", "application/json");
        if (configured) {
            builder.header("Authorization", authorization);
        }
        return builder;
    }

    private void requireKey() {
        if (!configured) {
            throw new IllegalStateException("Configure EASYPOST_API_KEY before using shipment operations.");
        }
    }
}
