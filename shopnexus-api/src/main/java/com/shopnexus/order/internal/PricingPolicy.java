package com.shopnexus.order.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;

/** Server-side pricing: the client never decides what it pays. */
@Component
public class PricingPolicy {

    private final CommerceProperties props;

    public PricingPolicy(CommerceProperties props) {
        this.props = props;
    }

    public record Totals(BigDecimal itemsTotal, BigDecimal deliveryFee, BigDecimal discount, BigDecimal total) {
    }

    public Totals price(BigDecimal itemsTotal) {
        var items = itemsTotal.setScale(2, RoundingMode.HALF_UP);
        var delivery = items.signum() == 0 || items.compareTo(props.freeDeliveryThreshold()) >= 0
                ? BigDecimal.ZERO.setScale(2) : props.deliveryFee().setScale(2, RoundingMode.HALF_UP);
        var discount = BigDecimal.ZERO.setScale(2);
        var total = items.add(delivery).subtract(discount).max(BigDecimal.ZERO);
        return new Totals(items, delivery, discount, total);
    }
}
