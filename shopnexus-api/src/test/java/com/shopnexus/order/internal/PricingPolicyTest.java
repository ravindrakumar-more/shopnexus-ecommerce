package com.shopnexus.order.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PricingPolicyTest {

    private final PricingPolicy pricing = new PricingPolicy(new CommerceProperties("INR", new BigDecimal("40"),
            new BigDecimal("499"), null));

    @Test
    void chargesDeliveryBelowThreshold() {
        var t = pricing.price(new BigDecimal("498.99"));
        assertThat(t.deliveryFee()).isEqualByComparingTo("40");
        assertThat(t.total()).isEqualByComparingTo("538.99");
    }

    @Test
    void deliveryIsFreeFromThreshold() {
        var t = pricing.price(new BigDecimal("499"));
        assertThat(t.deliveryFee()).isZero();
        assertThat(t.total()).isEqualByComparingTo("499");
    }

    @Test
    void emptyCartCostsNothing() {
        assertThat(pricing.price(BigDecimal.ZERO).total()).isZero();
    }
}
