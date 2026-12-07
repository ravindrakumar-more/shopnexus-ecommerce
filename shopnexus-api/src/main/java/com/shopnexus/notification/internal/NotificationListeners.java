package com.shopnexus.notification.internal;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

import com.shopnexus.identity.UserRegistered;
import com.shopnexus.invoice.InvoiceApi;
import com.shopnexus.invoice.InvoiceIssued;
import com.shopnexus.notification.gateway.EmailGateway.Attachment;
import com.shopnexus.order.OrderConfirmed;
import com.shopnexus.order.OrderStatusChanged;
import com.shopnexus.payment.PaymentFailed;

/** Maps business events to e-mails. Each listener runs asynchronously and is retried via the Modulith outbox. */
@Component
class NotificationListeners {

    private final EmailService email;
    private final InvoiceApi invoices;

    NotificationListeners(EmailService email, InvoiceApi invoices) {
        this.email = email;
        this.invoices = invoices;
    }

    @ApplicationModuleListener
    void on(UserRegistered e) {
        email.send(EmailTemplate.WELCOME, e.email(), e.fullName(), "Welcome to ShopNexus", Map.of(), "USER",
                String.valueOf(e.userId()), List.of());
    }

    @ApplicationModuleListener
    void on(OrderConfirmed e) {
        email.send(EmailTemplate.ORDER_CONFIRMED, e.customerEmail(), e.customerName(),
                "Order " + e.orderNumber() + " confirmed", Map.of("order", e, "money", new Money()), "ORDER",
                e.orderNumber(), List.of());
    }

    @ApplicationModuleListener
    void on(InvoiceIssued e) {
        var pdf = invoices.pdf(e.invoiceNumber())
                .orElseThrow(() -> new IllegalStateException("Invoice PDF " + e.invoiceNumber() + " not found"));
        email.send(EmailTemplate.INVOICE, e.customerEmail(), e.customerName(),
                "Invoice " + e.invoiceNumber() + " for order " + e.orderNumber(),
                Map.of("invoiceNumber", e.invoiceNumber(), "orderNumber", e.orderNumber(),
                        "amount", new Money().format(e.total())),
                "INVOICE", e.invoiceNumber(), List.of(new Attachment(pdf.fileName(), pdf.content())));
    }

    @ApplicationModuleListener
    void on(OrderStatusChanged e) {
        String headline;
        String message;
        switch (e.to()) {
            case PACKED -> { headline = "Your order is packed"; message = "order " + e.orderNumber() + " is packed and will be handed to our courier soon."; }
            case SHIPPED -> { headline = "Your order is on the way"; message = "order " + e.orderNumber() + " has shipped and should reach you in 2–3 days."; }
            case DELIVERED -> { headline = "Delivered!"; message = "order " + e.orderNumber() + " was delivered. We hope you love it — leave a review!"; }
            case CANCELLED -> { headline = "Your order was cancelled"; message = "order " + e.orderNumber() + " has been cancelled. Any amount paid online will be refunded to the original payment method within 5–7 business days."; }
            default -> { return; }
        }
        email.send(EmailTemplate.ORDER_STATUS, e.customerEmail(), e.customerName(), headline + " · " + e.orderNumber(),
                Map.of("headline", headline, "message", message, "orderNumber", e.orderNumber(),
                        "note", e.note() == null ? "" : e.note()),
                "ORDER_" + e.to().name(), e.orderNumber(), List.of());
    }

    @ApplicationModuleListener
    void on(PaymentFailed e) {
        email.send(EmailTemplate.PAYMENT_FAILED, e.customerEmail(), e.customerName(),
                "Payment failed for order " + e.orderNumber(),
                Map.of("orderNumber", e.orderNumber(), "reason", e.reason() == null ? "Declined" : e.reason()),
                "PAYMENT", e.paymentId(), List.of());
    }

    /** Indian-format currency for e-mail bodies. */
    public static final class Money {
        private final NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));

        Money() {
            nf.setMinimumFractionDigits(0);
            nf.setMaximumFractionDigits(2);
        }

        public String format(BigDecimal amount) {
            return "₹" + nf.format(amount);
        }
    }
}
