package com.shopnexus.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Published when an order is paid (or accepted as COD). Carries everything downstream modules need. */
public record OrderConfirmed(Long orderId, String orderNumber, Long userId, String customerEmail, String customerName,
        String paymentMethod, String paymentRef, String currency, BigDecimal itemsTotal, BigDecimal deliveryFee,
        BigDecimal discount, BigDecimal total, Instant placedAt, List<Line> lines, Address shippingAddress) {

    public record Line(Long productId, String title, String imageUrl, BigDecimal unitPrice, int quantity) {

        public BigDecimal lineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity));
        }
    }

    public record Address(String fullName, String phone, String line1, String line2, String city, String state,
            String pincode) {
    }
}
