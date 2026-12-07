package com.shopnexus.payment.gateway;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adapter for the PayNexus Payment Gateway API ({@code /gateway/v1}), authenticated with
 * {@code X-API-KEY} / {@code X-API-SECRET}. Contract: PayNexus docs/api/PAYMENT_GATEWAY_API.md.
 */
@Component
@ConditionalOnProperty(name = "shopnexus.payment.paynexus.mode", havingValue = "live")
class PayNexusHttpGateway implements PayNexusGateway {

    private final RestClient http;

    PayNexusHttpGateway(RestClient.Builder builder, PayNexusProperties props) {
        if (isBlank(props.apiKey()) || isBlank(props.apiSecret()) || isBlank(props.webhookSecret())) {
            throw new IllegalStateException(
                    "PAYNEXUS_API_KEY, PAYNEXUS_API_SECRET and PAYNEXUS_WEBHOOK_SECRET are required when PAYNEXUS_MODE=live");
        }
        var settings = HttpClientSettings.defaults().withTimeouts(props.timeout(), props.timeout());
        this.http = builder.baseUrl(props.baseUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .defaultHeader("X-API-KEY", props.apiKey())
                .defaultHeader("X-API-SECRET", props.apiSecret())
                .defaultStatusHandler(HttpStatusCode::isError, (rq, rs) -> {
                    throw new PayNexusException(rs.getStatusCode().value(), new String(rs.getBody().readAllBytes()));
                })
                .build();
    }

    /** PayNexus error body: {@code {status, error, code, message, timestamp}}. */
    public static class PayNexusException extends RuntimeException {
        PayNexusException(int status, String body) {
            super("PayNexus responded HTTP " + status + ": " + body);
        }
    }

    record SessionResponse(String id, String checkoutUrl, String status, BigDecimal amount, String orderId,
            String paymentId) {
    }

    record PaymentResponse(String paymentId, String sessionId, String orderId, BigDecimal amount, String status,
            String failureReason) {
    }

    @Override
    public Session createSession(CreateSession req) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", req.amount());
        body.put("currency", req.currency());
        body.put("orderId", req.orderId());
        body.put("description", req.description());
        if (req.customerEmail() != null) body.put("customerEmail", req.customerEmail());
        if (!isBlank(req.callbackUrl())) body.put("callbackUrl", req.callbackUrl());
        var res = http.post().uri("/checkout/sessions")
                .header("Idempotency-Key", req.idempotencyKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(SessionResponse.class);
        return new Session(res.id(), Status.PENDING, res.checkoutUrl(), null, null, null);
    }

    @Override
    public Session retrieveSession(String sessionId) {
        var s = http.get().uri("/checkout/sessions/{id}", sessionId).retrieve().body(SessionResponse.class);
        return switch (s.status()) {
            case "COMPLETED" -> fromPayment(s);
            case "CANCELLED" -> new Session(s.id(), Status.CANCELLED, s.checkoutUrl(), null, null, "Cancelled by customer");
            case "EXPIRED" -> new Session(s.id(), Status.EXPIRED, s.checkoutUrl(), null, null, "Checkout session expired");
            default -> latestAttempt(s);
        };
    }

    /** COMPLETED session → confirm the payment itself server-to-server before fulfilment. */
    private Session fromPayment(SessionResponse s) {
        var p = http.get().uri("/payments/{id}", s.paymentId()).retrieve().body(PaymentResponse.class);
        boolean ok = "SUCCESS".equals(p.status()) || p.status().endsWith("REFUNDED");
        return new Session(s.id(), ok ? Status.SUCCEEDED : Status.FAILED, s.checkoutUrl(), p.paymentId(), p.amount(),
                p.failureReason());
    }

    /** Still CREATED: the customer may have had a declined attempt; surface it if the session was abandoned. */
    private Session latestAttempt(SessionResponse s) {
        return new Session(s.id(), Status.PENDING, s.checkoutUrl(), null, null, null);
    }

    @Override
    public void refund(String paymentId, BigDecimal amount, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (amount != null) body.put("amount", amount);
        body.put("reason", reason == null ? "Order cancelled" : reason);
        http.post().uri("/payments/{id}/refunds", paymentId)
                .header("Idempotency-Key", "refund-" + paymentId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public boolean isSimulator() {
        return false;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
