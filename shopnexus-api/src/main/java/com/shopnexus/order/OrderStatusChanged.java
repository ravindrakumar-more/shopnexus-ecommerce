package com.shopnexus.order;

/** Published on every status change after confirmation (packed, shipped, delivered, cancelled). */
public record OrderStatusChanged(Long orderId, String orderNumber, Long userId, String customerEmail,
        String customerName, OrderStatus from, OrderStatus to, String note) {
}
