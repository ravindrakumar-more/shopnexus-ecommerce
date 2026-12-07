package com.shopnexus.payment.gateway;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * PayNexus merchant credentials (Dashboard → Developer / API in PayNexus).
 *
 * @param mode          {@code simulator} (default, no network) or {@code live}
 * @param baseUrl       gateway API base, e.g. {@code http://localhost:8080/gateway/v1}
 * @param apiKey        {@code pk_test_...} — sent as {@code X-API-KEY}
 * @param apiSecret     {@code sk_test_...} — sent as {@code X-API-SECRET}; server side only
 * @param webhookSecret {@code whsec_...} — verifies callback redirects and webhooks
 * @param callbackUrl   where the hosted checkout sends the shopper back (must match the registered host)
 */
@ConfigurationProperties("shopnexus.payment.paynexus")
public record PayNexusProperties(String mode, String baseUrl, String apiKey, String apiSecret, String webhookSecret,
        String callbackUrl, Duration timeout) {

    public PayNexusProperties {
        mode = mode == null || mode.isBlank() ? "simulator" : mode;
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
    }

    public boolean live() {
        return "live".equalsIgnoreCase(mode);
    }
}
