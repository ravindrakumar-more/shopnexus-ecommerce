package com.shopnexus.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/**
 * Verifies PayNexus signatures (HMAC-SHA256 with the merchant {@code webhookSecret}, constant-time comparison):
 * <ul>
 * <li>webhooks: {@code X-PayNexus-Signature: t=<unix>,v1=hex(hmac(t + "." + rawBody))}, max 5 minutes old</li>
 * <li>callback redirects: {@code paynexus_signature = hex(hmac(session_id|payment_id|order_id|status))}</li>
 * </ul>
 */
@Component
public class WebhookSignatureVerifier {

    private static final long TOLERANCE_SECONDS = 300;

    private final PayNexusProperties props;

    public WebhookSignatureVerifier(PayNexusProperties props) {
        this.props = props;
    }

    public boolean verify(String header, String payload) {
        if (header == null) return false;
        String t = null, v1 = null;
        for (String part : header.split(",")) {
            var kv = part.trim().split("=", 2);
            if (kv.length != 2) continue;
            if (kv[0].equals("t")) t = kv[1];
            if (kv[0].equals("v1")) v1 = kv[1];
        }
        if (t == null || v1 == null) return false;
        try {
            if (Math.abs(System.currentTimeMillis() / 1000 - Long.parseLong(t)) > TOLERANCE_SECONDS) return false;
        } catch (NumberFormatException e) {
            return false;
        }
        return matches(t + "." + payload, v1);
    }

    public boolean verifyCallback(String sessionId, String paymentId, String orderId, String status, String signature) {
        return matches(nz(sessionId) + "|" + nz(paymentId) + "|" + nz(orderId) + "|" + nz(status), signature);
    }

    private boolean matches(String message, String signature) {
        if (props.webhookSecret() == null || props.webhookSecret().isBlank() || signature == null) return false;
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.webhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            var expected = HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
