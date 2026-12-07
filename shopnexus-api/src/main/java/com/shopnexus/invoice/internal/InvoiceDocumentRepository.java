package com.shopnexus.invoice.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface InvoiceDocumentRepository extends JpaRepository<InvoiceDocument, Long> {
}
