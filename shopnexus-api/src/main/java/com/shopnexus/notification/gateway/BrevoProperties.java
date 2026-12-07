package com.shopnexus.notification.gateway;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Brevo transactional e-mail settings. {@code senderEmail} must be a sender verified in the Brevo account.
 */
@ConfigurationProperties("shopnexus.notification.brevo")
public record BrevoProperties(String apiKey, String baseUrl, String senderEmail, String senderName, Duration timeout) {

    public BrevoProperties {
        baseUrl = baseUrl == null ? "https://api.brevo.com/v3" : baseUrl;
        senderName = senderName == null ? "ShopNexus" : senderName;
        timeout = timeout == null ? Duration.ofSeconds(10) : timeout;
    }

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && senderEmail != null && !senderEmail.isBlank();
    }
}
