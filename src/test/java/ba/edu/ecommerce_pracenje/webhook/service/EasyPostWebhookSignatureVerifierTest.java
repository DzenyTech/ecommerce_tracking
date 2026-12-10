package ba.edu.ecommerce_pracenje.webhook.service;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EasyPostWebhookSignatureVerifierTest {
    @Test
    void acceptsValidHexSignature() throws Exception {
        String payload = "{\"id\":\"evt_test\"}";
        EasyPostWebhookSignatureVerifier verifier = new EasyPostWebhookSignatureVerifier("webhook-secret");

        assertTrue(verifier.isValid(payload, "hmac-sha256-hex=" + sign(payload)));
    }

    @Test
    void rejectsTamperedPayload() throws Exception {
        String payload = "{\"id\":\"evt_test\"}";
        EasyPostWebhookSignatureVerifier verifier = new EasyPostWebhookSignatureVerifier("webhook-secret");

        assertFalse(verifier.isValid(payload + " ", sign(payload)));
    }

    @Test
    void rejectsRequestsWhenSecretIsNotConfigured() throws Exception {
        String payload = "{\"id\":\"evt_test\"}";
        EasyPostWebhookSignatureVerifier verifier = new EasyPostWebhookSignatureVerifier("");

        assertFalse(verifier.isValid(payload, sign(payload)));
    }

    private String sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("webhook-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }
}
