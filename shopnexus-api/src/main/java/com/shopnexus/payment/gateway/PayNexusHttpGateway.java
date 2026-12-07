package com.shopnexus.payment.gateway;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * PayNexus REST adapter. Endpoint paths and JSON field names are isolated here, so aligning with the official
 * PayNexus API reference only touches this class.
 */
@Component
@ConditionalOnProperty(name = "shopnexus.payment.paynexus.mode", havingValue = "live")
class PayNexusHttpGateway implements PayNexusGateway {

    private final RestClient http;

    PayNexusHttpGateway(RestClient.Builder builder, PayNexusProperties props) {
        if (props.apiKey() == null || props.apiKey().isBlank()) {
            throw new IllegalStateException("PAYNEXUS_API_KEY is required when shopnexus.payment.paynexus.mode=live");
        }
        var settings = HttpClientSettings.defaults().withTimeouts(props.timeout(), props.timeout());
        this.http = builder.baseUrl(props.baseUrl())
                .requestFactory(ClientHttpRequestFactoryBuilder.detect().build(settings))
                .defaultHeader("Authorization", "Bearer " + props.apiKey())
                .build();
    }

    record IntentResponse(String id, String status, String client_secret, String checkout_url, String failure_reason) {
        Intent toIntent() {
            return new Intent(id, map(status), client_secret, checkout_url, failure_reason);
        }

        private static Status map(String s) {
            if (s == null) return Status.PROCESSING;
            return switch (s.toLowerCase()) {
                case "succeeded", "captured", "paid" -> Status.SUCCEEDED;
                case "failed", "declined" -> Status.FAILED;
                case "cancelled", "canceled", "expired" -> Status.CANCELLED;
                case "requires_action", "created", "requires_payment_method" -> Status.REQUIRES_ACTION;
                default -> Status.PROCESSING;
            };
        }
    }

    @Override
    public Intent createIntent(CreateIntent req) {
        var body = Map.of(
                "amount", req.amountMinor(),
                "currency", req.currency(),
                "reference", req.reference(),
                "customer", Map.of("email", req.customerEmail() == null ? "" : req.customerEmail()),
                "return_url", req.returnUrl() == null ? "" : req.returnUrl());
        var res = http.post().uri("/v1/payment_intents")
                .header("Idempotency-Key", req.idempotencyKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, (rq, rs) -> {
                    throw new IllegalStateException("PayNexus rejected the payment intent: HTTP " + rs.getStatusCode());
                })
                .body(IntentResponse.class);
        return res.toIntent();
    }

    @Override
    public Intent retrieveIntent(String intentId) {
        return http.get().uri("/v1/payment_intents/{id}", intentId).retrieve().body(IntentResponse.class).toIntent();
    }

    @Override
    public void refund(String intentId, long amountMinor, String reason) {
        http.post().uri("/v1/refunds").contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", "refund-" + intentId)
                .body(Map.of("payment_intent", intentId, "amount", amountMinor, "reason", reason))
                .retrieve().toBodilessEntity();
    }

    @Override
    public boolean isSimulator() {
        return false;
    }
}
