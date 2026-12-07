package com.shopnexus.invoice;

import java.math.BigDecimal;

/** An invoice PDF is ready for an order. */
public record InvoiceIssued(String invoiceNumber, String orderNumber, Long userId, String customerEmail,
        String customerName, BigDecimal total, String currency) {
}
