package com.shopnexus.order;

import java.util.EnumSet;
import java.util.Set;

/** Order lifecycle. Allowed transitions are encoded here so every module agrees on them. */
public enum OrderStatus {
    PENDING_PAYMENT, CONFIRMED, PACKED, SHIPPED, DELIVERED, CANCELLED, PAYMENT_FAILED;

    public Set<OrderStatus> next() {
        return switch (this) {
            case PENDING_PAYMENT -> EnumSet.of(CONFIRMED, PAYMENT_FAILED, CANCELLED);
            case CONFIRMED -> EnumSet.of(PACKED, CANCELLED);
            case PACKED -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED -> EnumSet.of(DELIVERED);
            case DELIVERED, CANCELLED, PAYMENT_FAILED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canMoveTo(OrderStatus target) {
        return next().contains(target);
    }

    public boolean countsAsRevenue() {
        return this == CONFIRMED || this == PACKED || this == SHIPPED || this == DELIVERED;
    }
}
