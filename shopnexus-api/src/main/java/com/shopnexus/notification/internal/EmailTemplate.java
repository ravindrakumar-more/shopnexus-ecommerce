package com.shopnexus.notification.internal;

/** Catalogue of e-mail templates ({@code templates/email/<view>.html}). */
enum EmailTemplate {
    WELCOME("welcome"),
    ORDER_CONFIRMED("order-confirmed"),
    INVOICE("invoice"),
    ORDER_STATUS("order-status"),
    PAYMENT_FAILED("payment-failed");

    final String view;

    EmailTemplate(String view) {
        this.view = view;
    }
}
