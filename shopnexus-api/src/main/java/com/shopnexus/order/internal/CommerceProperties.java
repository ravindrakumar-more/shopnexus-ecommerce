package com.shopnexus.order.internal;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param deliveryFee            flat delivery fee below the free-delivery threshold
 * @param freeDeliveryThreshold  items total from which delivery is free
 * @param paymentWindow          unpaid online orders are cancelled (and stock released) after this
 */
@ConfigurationProperties("shopnexus.commerce")
public record CommerceProperties(String currency, BigDecimal deliveryFee, BigDecimal freeDeliveryThreshold,
        Duration paymentWindow) {

    public CommerceProperties {
        currency = currency == null ? "INR" : currency;
        deliveryFee = deliveryFee == null ? new BigDecimal("40") : deliveryFee;
        freeDeliveryThreshold = freeDeliveryThreshold == null ? new BigDecimal("499") : freeDeliveryThreshold;
        paymentWindow = paymentWindow == null ? Duration.ofMinutes(30) : paymentWindow;
    }
}
