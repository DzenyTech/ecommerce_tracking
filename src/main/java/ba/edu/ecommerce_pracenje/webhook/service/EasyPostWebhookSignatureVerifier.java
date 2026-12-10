package ba.edu.ecommerce_pracenje.webhook.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class EasyPostWebhookSignatureVerifier {
    private final String secret;

    public EasyPostWebhookSignatureVerifier(
            @Value("${easypost.webhook-secret:}") String secret) {
        this.secret = secret == null ? "" : secret;
    }

    public boolean isValid(String payload, String signatureHeader) {
        if (secret.isBlank() || payload == null || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String signature = signatureHeader.trim();
            if (signature.startsWith("hmac-sha256-hex=")) {
                return matches(HexFormat.of().formatHex(digest), signature.substring("hmac-sha256-hex=".length()));
            }
            if (signature.startsWith("hmac-sha256-base64=")) {
                return matches(Base64.getEncoder().encodeToString(digest),
                        signature.substring("hmac-sha256-base64=".length()));
            }
            if (signature.startsWith("hmac-sha256=")) {
                signature = signature.substring("hmac-sha256=".length());
            }
            return matches(HexFormat.of().formatHex(digest), signature)
                    || matches(Base64.getEncoder().encodeToString(digest), signature);
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("Could not verify EasyPost webhook signature.", exception);
        }
    }

    private boolean matches(String expected, String provided) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }
}
