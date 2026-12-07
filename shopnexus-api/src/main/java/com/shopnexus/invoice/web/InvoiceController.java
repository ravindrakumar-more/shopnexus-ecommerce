package com.shopnexus.invoice.web;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.invoice.InvoiceApi.InvoicePdf;
import com.shopnexus.invoice.internal.InvoiceService;
import com.shopnexus.invoice.internal.InvoiceService.InvoiceSummary;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Invoices")
class InvoiceController {

    private final InvoiceService invoices;

    InvoiceController(InvoiceService invoices) {
        this.invoices = invoices;
    }

    @GetMapping("/api/invoices/by-order/{orderNumber}")
    ResponseEntity<InvoiceSummary> summary(@PathVariable String orderNumber,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.of(invoices.summaryForCustomer(orderNumber, user.id()));
    }

    @GetMapping("/api/invoices/by-order/{orderNumber}/pdf")
    ResponseEntity<byte[]> pdf(@PathVariable String orderNumber, @AuthenticationPrincipal AuthenticatedUser user) {
        return asPdf(invoices.pdfForCustomer(orderNumber, user.id()));
    }

    @GetMapping("/api/admin/invoices")
    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<InvoiceSummary> search(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return invoices.search(q, page, size);
    }

    @GetMapping("/api/admin/invoices/{invoiceNumber}/pdf")
    @PreAuthorize("hasRole('ADMIN')")
    ResponseEntity<byte[]> adminPdf(@PathVariable String invoiceNumber) {
        return asPdf(invoices.pdf(invoiceNumber).orElseThrow(() -> new NotFoundException("Invoice", invoiceNumber)));
    }

    private static ResponseEntity<byte[]> asPdf(InvoicePdf pdf) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.fileName()).build().toString())
                .body(pdf.content());
    }
}
