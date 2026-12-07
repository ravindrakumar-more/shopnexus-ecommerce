package com.shopnexus.invoice;

import java.util.Optional;

/** Public API of the invoice module. */
public interface InvoiceApi {

    Optional<InvoicePdf> pdf(String invoiceNumber);

    long countIssued();

    record InvoicePdf(String invoiceNumber, String fileName, byte[] content) {
    }
}
