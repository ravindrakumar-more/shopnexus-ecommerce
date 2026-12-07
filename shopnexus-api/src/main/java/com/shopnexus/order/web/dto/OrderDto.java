package com.shopnexus.order.web.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.shopnexus.order.internal.Order;

/** Order as shown to customers and admins. {@code id} is the public order number. */
public record OrderDto(String id, Long userId, String customerEmail, List<Item> items, BigDecimal itemsTotal,
        BigDecimal deliveryFee, BigDecimal discount, BigDecimal total, String currency, String gateway,
        String paymentId, String status, Instant placedAt, Address address, List<History> history,
        boolean cancellable) {

    public OrderDto withPaymentId(String paymentId) {
        return new OrderDto(id, userId, customerEmail, items, itemsTotal, deliveryFee, discount, total, currency,
                gateway, paymentId, status, placedAt, address, history, cancellable);
    }

    public record Item(String productId, String title, BigDecimal price, int qty, String image) {
    }

    public record Address(String fullName, String phone, String line1, String line2, String city, String state,
            String pincode) {
    }

    public record History(String status, String note, Instant at) {
    }

    public static OrderDto from(Order o, boolean withHistory) {
        var a = o.getShippingAddress();
        return new OrderDto(o.getOrderNumber(), o.getUserId(), o.getCustomerEmail(),
                o.getItems().stream().map(i -> new Item(String.valueOf(i.getProductId()), i.getProductTitle(),
                        i.getUnitPrice(), i.getQuantity(), i.getImageUrl())).toList(),
                o.getItemsTotal(), o.getDeliveryFee(), o.getDiscount(), o.getTotal(), o.getCurrency(),
                o.getPaymentMethod().name().toLowerCase(), o.getPaymentRef(), o.getStatus().name().toLowerCase(),
                o.getPlacedAt(),
                new Address(a.fullName(), a.phone(), a.line1(), a.line2(), a.city(), a.state(), a.pincode()),
                withHistory ? o.getHistory().stream().map(h -> new History(h.getStatus().name().toLowerCase(),
                        h.getNote(), h.getChangedAt())).toList() : List.of(),
                o.getStatus().canMoveTo(com.shopnexus.order.OrderStatus.CANCELLED));
    }
}
