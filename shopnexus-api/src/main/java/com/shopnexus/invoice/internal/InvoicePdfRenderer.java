package com.shopnexus.invoice.internal;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

/** Renders {@code templates/invoice/invoice.html} (XHTML) to PDF bytes. */
@Component
class InvoicePdfRenderer {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
            .withZone(ZoneId.of("Asia/Kolkata"));

    private final TemplateEngine templates;
    private final InvoiceProperties props;

    InvoicePdfRenderer(TemplateEngine templates, InvoiceProperties props) {
        this.templates = templates;
        this.props = props;
    }

    byte[] render(Invoice invoice) {
        var ctx = new Context(Locale.ENGLISH);
        ctx.setVariable("inv", invoice);
        ctx.setVariable("seller", props);
        ctx.setVariable("issuedAt", DATE.format(invoice.getIssuedAt()));
        ctx.setVariable("fmt", new Money(invoice.getCurrency()));
        var html = templates.process("invoice/invoice", ctx);
        try (var out = new ByteArrayOutputStream()) {
            new PdfRendererBuilder().withHtmlContent(html, null).toStream(out).run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Invoice PDF rendering failed", e);
        }
    }

    /** Formats amounts for the template, e.g. "Rs. 1,299.00" (the built-in PDF fonts have no ₹ glyph). */
    public static final class Money {
        private final String symbol;
        private final NumberFormat nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"));

        Money(String currency) {
            this.symbol = "INR".equals(currency) ? "Rs. " : currency + " ";
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
        }

        public String format(BigDecimal amount) {
            return symbol + nf.format(amount);
        }
    }
}
