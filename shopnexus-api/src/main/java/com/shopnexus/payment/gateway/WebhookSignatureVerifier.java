package com.shopnexus.payment.gateway;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/** Verifies {@code X-PayNexus-Signature: t=<unix>,v1=<hex hmac-sha256(t + "." + body)>} in constant time. */
@Component
public class WebhookSignatureVerifier {

    private static final long TOLERANCE_SECONDS = 300;

    private final PayNexusProperties props;

    WebhookSignatureVerifier(PayNexusProperties props) {
        this.props = props;
    }

    public boolean verify(String header, String payload) {
        if (props.webhookSecret() == null || props.webhookSecret().isBlank() || header == null) return false;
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
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.webhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            var expected = HexFormat.of().formatHex(mac.doFinal((t + "." + payload).getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), v1.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }
}
