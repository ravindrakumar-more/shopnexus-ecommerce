package com.shopnexus.payment;

import java.math.BigDecimal;

/** Money captured (PayNexus) or accepted for collection (COD). */
public record PaymentCompleted(String paymentId, Long orderId, String orderNumber, PaymentMethod method,
        String gatewayReference, BigDecimal amount) {
}
