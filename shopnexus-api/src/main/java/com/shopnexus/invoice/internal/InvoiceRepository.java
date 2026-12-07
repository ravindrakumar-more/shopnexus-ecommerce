package com.shopnexus.invoice.internal;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @EntityGraph(attributePaths = "lines")
    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    @EntityGraph(attributePaths = "lines")
    Optional<Invoice> findByOrderId(Long orderId);

    Optional<Invoice> findByOrderNumber(String orderNumber);

    boolean existsByOrderId(Long orderId);

    long countByStatus(Invoice.Status status);

    @Query("""
            select i from Invoice i
            where :q is null or lower(i.invoiceNumber) like lower(concat('%', cast(:q as string), '%'))
               or lower(i.orderNumber) like lower(concat('%', cast(:q as string), '%'))
               or lower(i.customerEmail) like lower(concat('%', cast(:q as string), '%'))
            order by i.issuedAt desc
            """)
    Page<Invoice> search(String q, Pageable pageable);

    @Query(value = "select nextval('billing.invoice_number_seq')", nativeQuery = true)
    long nextNumber();
}
