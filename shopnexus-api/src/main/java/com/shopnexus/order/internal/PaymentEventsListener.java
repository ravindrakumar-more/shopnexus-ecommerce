package com.shopnexus.order.internal;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.shopnexus.payment.PaymentCompleted;
import com.shopnexus.payment.PaymentFailed;

/**
 * Reacts to payment outcomes. {@code @ApplicationModuleListener} = async, after the publisher's commit, in a new
 * transaction, with the event persisted in the Modulith outbox until the listener succeeds.
 */
@Component
class PaymentEventsListener {

    private final OrderService orders;

    PaymentEventsListener(OrderService orders) {
        this.orders = orders;
    }

    @ApplicationModuleListener
    void on(PaymentCompleted event) {
        orders.onPaymentCompleted(event);
    }

    @ApplicationModuleListener
    void on(PaymentFailed event) {
        orders.onPaymentFailed(event);
    }
}
