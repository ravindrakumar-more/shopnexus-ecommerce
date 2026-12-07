/**
 * Invoicing: issues an invoice (with a rendered PDF) for every confirmed order and voids it on cancellation.
 * Owns the {@code billing} schema. Publishes {@link com.shopnexus.invoice.InvoiceIssued}.
 */
@ApplicationModule(displayName = "Invoice")
package com.shopnexus.invoice;

import org.springframework.modulith.ApplicationModule;
