package com.shopnexus.payment.gateway;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param mode           {@code simulator} (default, no network) or {@code live}
 * @param baseUrl        PayNexus API base URL
 * @param apiKey         secret API key (server side only)
 * @param webhookSecret  HMAC-SHA256 secret used to verify webhook signatures
 * @param returnUrl      where the hosted checkout sends the shopper back to
 */
@ConfigurationProperties("shopnexus.payment.paynexus")
public record PayNexusProperties(String mode, String baseUrl, String apiKey, String webhookSecret, String returnUrl,
        Duration timeout) {

    public PayNexusProperties {
        mode = mode == null || mode.isBlank() ? "simulator" : mode;
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
    }

    public boolean live() {
        return "live".equalsIgnoreCase(mode);
    }
}
