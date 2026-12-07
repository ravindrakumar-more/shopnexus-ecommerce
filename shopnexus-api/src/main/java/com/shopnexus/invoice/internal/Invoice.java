package com.shopnexus.invoice.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.shopnexus.order.OrderConfirmed;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "invoices", schema = "billing")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Invoice {

    public enum Status { ISSUED, VOID }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 30)
    private String invoiceNumber;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(name = "order_number", nullable = false, length = 20)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(name = "customer_email", length = 320)
    private String customerEmail;

    @Column(name = "bill_name", nullable = false, length = 150)
    private String billName;

    @Column(name = "bill_phone", nullable = false, length = 20)
    private String billPhone;

    @Column(name = "bill_line1", nullable = false)
    private String billLine1;

    @Column(name = "bill_line2")
    private String billLine2;

    @Column(name = "bill_city", nullable = false, length = 100)
    private String billCity;

    @Column(name = "bill_state", nullable = false, length = 100)
    private String billState;

    @Column(name = "bill_pincode", nullable = false, length = 10)
    private String billPincode;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "items_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal itemsTotal;

    @Column(name = "delivery_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal deliveryFee;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal discount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "payment_method", nullable = false, length = 20)
    private String paymentMethod;

    @Column(name = "payment_ref", length = 64)
    private String paymentRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "void_reason")
    private String voidReason;

    @Version
    private long version;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo")
    private List<InvoiceLine> lines = new ArrayList<>();

    static Invoice issue(String number, OrderConfirmed o) {
        var inv = new Invoice();
        inv.invoiceNumber = number;
        inv.orderId = o.orderId();
        inv.orderNumber = o.orderNumber();
        inv.userId = o.userId();
        inv.customerName = o.customerName() == null ? o.shippingAddress().fullName() : o.customerName();
        inv.customerEmail = o.customerEmail();
        var a = o.shippingAddress();
        inv.billName = a.fullName();
        inv.billPhone = a.phone();
        inv.billLine1 = a.line1();
        inv.billLine2 = a.line2();
        inv.billCity = a.city();
        inv.billState = a.state();
        inv.billPincode = a.pincode();
        inv.currency = o.currency();
        inv.itemsTotal = o.itemsTotal();
        inv.deliveryFee = o.deliveryFee();
        inv.discount = o.discount();
        inv.total = o.total();
        inv.paymentMethod = o.paymentMethod();
        inv.paymentRef = o.paymentRef();
        inv.status = Status.ISSUED;
        inv.issuedAt = Instant.now();
        int n = 1;
        for (var l : o.lines()) {
            inv.lines.add(new InvoiceLine(inv, n++, l.productId(), l.title(), l.unitPrice(), l.quantity()));
        }
        return inv;
    }

    void voidInvoice(String reason) {
        if (status == Status.VOID) return;
        status = Status.VOID;
        voidedAt = Instant.now();
        voidReason = reason == null ? null : reason.length() > 255 ? reason.substring(0, 255) : reason;
    }
}
