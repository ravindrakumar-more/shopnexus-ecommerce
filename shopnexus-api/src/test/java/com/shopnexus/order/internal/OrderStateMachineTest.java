package com.shopnexus.order.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.shopnexus.order.OrderStatus;
import com.shopnexus.payment.PaymentMethod;
import com.shopnexus.shared.error.BusinessRuleException;

class OrderStateMachineTest {

    private Order newOrder() {
        return new Order("SN000000TEST", 1L, "a@b.c", PaymentMethod.PAYNEXUS, "INR",
                new ShippingAddress("A", "9999999999", "l1", null, "c", "s", "560001"));
    }

    @Test
    void happyPathRecordsHistory() {
        var o = newOrder();
        o.transitionTo(OrderStatus.CONFIRMED, null, "system");
        o.transitionTo(OrderStatus.PACKED, null, "admin");
        o.transitionTo(OrderStatus.SHIPPED, null, "admin");
        o.transitionTo(OrderStatus.DELIVERED, null, "admin");
        assertThat(o.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(o.getHistory()).hasSize(5);
    }

    @Test
    void shippedOrdersCannotBeCancelled() {
        var o = newOrder();
        o.transitionTo(OrderStatus.CONFIRMED, null, "system");
        o.transitionTo(OrderStatus.PACKED, null, "admin");
        o.transitionTo(OrderStatus.SHIPPED, null, "admin");
        assertThatThrownBy(() -> o.transitionTo(OrderStatus.CANCELLED, null, "customer"))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void cannotSkipConfirmation() {
        assertThatThrownBy(() -> newOrder().transitionTo(OrderStatus.SHIPPED, null, "admin"))
                .isInstanceOf(BusinessRuleException.class);
    }
}
