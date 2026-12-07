package com.shopnexus.payment.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

class WebhookSignatureVerifierTest {

    private static final String SECRET = "whsec_test";
    private final WebhookSignatureVerifier verifier = new WebhookSignatureVerifier(
            new PayNexusProperties("live", "http://x", "k", "s", SECRET, null, null));

    private static String sign(long t, String body) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "t=" + t + ",v1=" + HexFormat.of().formatHex(mac.doFinal((t + "." + body).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void acceptsValidSignature() throws Exception {
        var body = "{\"data\":{\"id\":\"pi_1\"}}";
        assertThat(verifier.verify(sign(System.currentTimeMillis() / 1000, body), body)).isTrue();
    }

    @Test
    void rejectsTamperedBody() throws Exception {
        long t = System.currentTimeMillis() / 1000;
        assertThat(verifier.verify(sign(t, "{}"), "{\"x\":1}")).isFalse();
    }

    @Test
    void verifiesCallbackRedirectSignature() throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        var sig = HexFormat.of().formatHex(mac.doFinal("cks_1|pay_1|SN1|SUCCESS".getBytes(StandardCharsets.UTF_8)));
        assertThat(verifier.verifyCallback("cks_1", "pay_1", "SN1", "SUCCESS", sig)).isTrue();
        assertThat(verifier.verifyCallback("cks_1", "pay_1", "SN1", "FAILED", sig)).isFalse();
    }

    @Test
    void rejectsReplayedOldSignature() throws Exception {
        var body = "{}";
        assertThat(verifier.verify(sign(System.currentTimeMillis() / 1000 - 3600, body), body)).isFalse();
    }
}
