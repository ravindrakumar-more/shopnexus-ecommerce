package com.shopnexus.payment;

public record PaymentFailed(String paymentId, Long orderId, String orderNumber, String reason, String customerEmail,
        String customerName) {
}
