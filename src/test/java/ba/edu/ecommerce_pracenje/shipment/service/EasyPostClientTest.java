package ba.edu.ecommerce_pracenje.shipment.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EasyPostClientTest {
    @Test
    void createShipmentSendsJsonShipmentEnvelope() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicReference<String> requestPath = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> contentLength = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        server.createContext("/v2/shipments", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            contentLength.set(exchange.getRequestHeaders().getFirst("Content-Length"));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"id\":\"shp_test\",\"rates\":[]}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", MediaType.APPLICATION_JSON_VALUE);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();

        try {
            EasyPostClient client = new EasyPostClient(
                    "test-key",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v2",
                    new ObjectMapper());
            Map<String, Object> payload = Map.of(
                    "to_address", Map.of("city", "San Francisco", "state", "CA"),
                    "from_address", Map.of("city", "San Francisco"),
                    "parcel", Map.of("weight", 16));

            var response = client.createShipment(payload);
            var requestJson = new ObjectMapper().readTree(requestBody.get());

            assertEquals("shp_test", response.path("id").asText());
            assertEquals("/v2/shipments", requestPath.get());
            assertTrue(contentType.get().startsWith(MediaType.APPLICATION_JSON_VALUE));
            assertTrue(contentLength.get() != null && !contentLength.get().isBlank());
            assertEquals("Basic dGVzdC1rZXk6", authorization.get());
            assertEquals("San Francisco",
                    requestJson.path("shipment").path("to_address").path("city").asText());
            assertEquals("CA", requestJson.path("shipment").path("to_address").path("state").asText());
            assertTrue(requestJson.path("shipment").has("from_address"));
            assertTrue(requestJson.path("shipment").has("parcel"));
        } finally {
            server.stop(0);
        }
    }
}
