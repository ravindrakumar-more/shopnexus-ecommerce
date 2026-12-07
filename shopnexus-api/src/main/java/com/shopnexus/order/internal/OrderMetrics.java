package com.shopnexus.order.internal;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/** Business metrics exported to Prometheus as {@code shopnexus_orders_total{event,payment_method}} etc. */
@Component
class OrderMetrics {

    private final MeterRegistry registry;

    OrderMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    void placed(Order o) {
        counter("placed", o).increment();
    }

    void confirmed(Order o) {
        counter("confirmed", o).increment();
        registry.counter("shopnexus.revenue", "currency", o.getCurrency()).increment(o.getTotal().doubleValue());
    }

    void cancelled(Order o) {
        counter("cancelled", o).increment();
    }

    void paymentFailed(Order o) {
        counter("payment_failed", o).increment();
    }

    private Counter counter(String event, Order o) {
        return Counter.builder("shopnexus.orders").description("Order lifecycle events")
                .tag("event", event).tag("payment_method", o.getPaymentMethod().name()).register(registry);
    }
}
