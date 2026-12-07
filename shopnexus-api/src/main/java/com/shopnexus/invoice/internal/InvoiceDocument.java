package com.shopnexus.invoice.internal;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "invoice_documents", schema = "billing")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class InvoiceDocument {

    @Id
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "file_name", nullable = false, length = 100)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = 50)
    private String contentType;

    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false)
    private byte[] content;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    InvoiceDocument(Long invoiceId, String fileName, byte[] content) {
        this.invoiceId = invoiceId;
        this.fileName = fileName;
        this.contentType = "application/pdf";
        this.content = content;
        this.sizeBytes = content.length;
    }

    void replace(byte[] content) {
        this.content = content;
        this.sizeBytes = content.length;
    }
}
