package com.shopnexus.payment;

import java.math.BigDecimal;

/** Public API of the payment module. */
public interface PaymentApi {

    /**
     * Starts a payment for an order. For COD the payment is accepted immediately and {@link PaymentCompleted} is
     * published; for PayNexus a gateway intent is created and the client completes it.
     */
    PaymentSession initiate(PaymentRequest request);

    /** Refunds (or voids) the payment of a cancelled order, if any money was captured. */
    void refundForOrder(Long orderId, String reason);

    record PaymentRequest(Long orderId, String orderNumber, Long userId, BigDecimal amount, String currency,
            PaymentMethod method, String customerEmail, String customerName) {
    }

    record PaymentSession(String paymentId, PaymentMethod method, String status, String gatewayReference,
            String clientSecret, String checkoutUrl, boolean simulated) {
    }
}
