package com.shopnexus.invoice.internal;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.shopnexus.order.OrderConfirmed;
import com.shopnexus.order.OrderStatus;
import com.shopnexus.order.OrderStatusChanged;

@Component
class OrderEventsListener {

    private final InvoiceService invoices;

    OrderEventsListener(InvoiceService invoices) {
        this.invoices = invoices;
    }

    @ApplicationModuleListener
    void on(OrderConfirmed event) {
        invoices.issueFor(event);
    }

    @ApplicationModuleListener
    void on(OrderStatusChanged event) {
        if (event.to() == OrderStatus.CANCELLED) {
            invoices.voidFor(event.orderId(), event.note());
        }
    }
}
