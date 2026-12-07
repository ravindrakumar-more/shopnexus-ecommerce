package com.shopnexus.invoice.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Year;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.invoice.InvoiceApi;
import com.shopnexus.invoice.InvoiceIssued;
import com.shopnexus.order.OrderConfirmed;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.web.PageResponse;

@Service
@Transactional(readOnly = true)
public class InvoiceService implements InvoiceApi {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceRepository invoices;
    private final InvoiceDocumentRepository documents;
    private final InvoicePdfRenderer renderer;
    private final InvoiceProperties props;
    private final ApplicationEventPublisher events;

    InvoiceService(InvoiceRepository invoices, InvoiceDocumentRepository documents, InvoicePdfRenderer renderer,
            InvoiceProperties props, ApplicationEventPublisher events) {
        this.invoices = invoices;
        this.documents = documents;
        this.renderer = renderer;
        this.props = props;
        this.events = events;
    }

    public record InvoiceSummary(String invoiceNumber, String orderNumber, Long userId, String customerName,
            String customerEmail, BigDecimal total, String currency, String status, Instant issuedAt,
            String voidReason) {

        static InvoiceSummary of(Invoice i) {
            return new InvoiceSummary(i.getInvoiceNumber(), i.getOrderNumber(), i.getUserId(), i.getCustomerName(),
                    i.getCustomerEmail(), i.getTotal(), i.getCurrency(), i.getStatus().name(), i.getIssuedAt(),
                    i.getVoidReason());
        }
    }

    /** Issues exactly one invoice per order (idempotent under event redelivery). */
    @Transactional
    public void issueFor(OrderConfirmed order) {
        if (invoices.existsByOrderId(order.orderId())) return;
        var number = "%s-%d-%06d".formatted(props.prefix(), Year.now().getValue(), invoices.nextNumber());
        var invoice = invoices.saveAndFlush(Invoice.issue(number, order));
        var pdf = renderer.render(invoice);
        documents.save(new InvoiceDocument(invoice.getId(), number + ".pdf", pdf));
        log.info("Issued invoice {} for order {} ({} bytes)", number, order.orderNumber(), pdf.length);
        events.publishEvent(new InvoiceIssued(number, order.orderNumber(), order.userId(), order.customerEmail(),
                invoice.getCustomerName(), invoice.getTotal(), invoice.getCurrency()));
    }

    /** Cancelled order: the invoice stays on record but is marked VOID and its PDF re-rendered with a watermark. */
    @Transactional
    public void voidFor(Long orderId, String reason) {
        invoices.findByOrderId(orderId).ifPresent(inv -> {
            if (inv.getStatus() == Invoice.Status.VOID) return;
            inv.voidInvoice(reason);
            var pdf = renderer.render(inv);
            documents.findById(inv.getId()).ifPresentOrElse(d -> d.replace(pdf),
                    () -> documents.save(new InvoiceDocument(inv.getId(), inv.getInvoiceNumber() + ".pdf", pdf)));
        });
    }

    @Override
    public Optional<InvoicePdf> pdf(String invoiceNumber) {
        return invoices.findByInvoiceNumber(invoiceNumber).flatMap(inv -> documents.findById(inv.getId())
                .map(d -> new InvoicePdf(inv.getInvoiceNumber(), d.getFileName(), d.getContent())));
    }

    @Override
    public long countIssued() {
        return invoices.countByStatus(Invoice.Status.ISSUED);
    }

    public InvoicePdf pdfForCustomer(String orderNumber, Long userId) {
        var inv = invoices.findByOrderNumber(orderNumber).filter(i -> i.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Invoice for order", orderNumber));
        return pdf(inv.getInvoiceNumber()).orElseThrow(() -> new NotFoundException("Invoice", inv.getInvoiceNumber()));
    }

    public Optional<InvoiceSummary> summaryForCustomer(String orderNumber, Long userId) {
        return invoices.findByOrderNumber(orderNumber).filter(i -> i.getUserId().equals(userId)).map(InvoiceSummary::of);
    }

    public PageResponse<InvoiceSummary> search(String q, int page, int size) {
        return PageResponse.of(invoices.search(q == null || q.isBlank() ? null : q.trim(),
                PageRequest.of(page, Math.min(size, 100))), InvoiceSummary::of);
    }
}
