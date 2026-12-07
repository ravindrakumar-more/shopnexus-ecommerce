package com.shopnexus.payment.internal;

import java.math.BigDecimal;
import java.util.UUID;

import com.shopnexus.payment.PaymentMethod;
import com.shopnexus.shared.persistence.AuditedEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments", schema = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends AuditedEntity {

    public enum Status { CREATED, PENDING_COLLECTION, SUCCEEDED, FAILED, REFUNDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true)
    private UUID publicId;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(name = "order_number", nullable = false, length = 20)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "gateway_ref", length = 100, unique = true)
    private String gatewayRef;

    @Column(name = "gateway_payment_id", length = 100)
    private String gatewayPaymentId;

    @Column(name = "client_secret")
    private String clientSecret;

    @Column(name = "checkout_url", length = 1024)
    private String checkoutUrl;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "customer_email", length = 320)
    private String customerEmail;

    @Column(name = "customer_name", length = 150)
    private String customerName;

    Payment(Long orderId, String orderNumber, Long userId, PaymentMethod method, BigDecimal amount, String currency,
            String customerEmail, String customerName) {
        this.publicId = UUID.randomUUID();
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.method = method;
        this.amount = amount;
        this.currency = currency;
        this.customerEmail = customerEmail;
        this.customerName = customerName;
        this.status = Status.CREATED;
    }

    void attachSession(String sessionId, String checkoutUrl) {
        this.gatewayRef = sessionId;
        this.checkoutUrl = checkoutUrl;
    }

    void succeed(String gatewayPaymentId) {
        this.gatewayPaymentId = gatewayPaymentId;
        succeed();
    }

    boolean isFinal() {
        return status == Status.SUCCEEDED || status == Status.FAILED || status == Status.REFUNDED
                || status == Status.PENDING_COLLECTION;
    }

    void succeed() {
        status = Status.SUCCEEDED;
        failureReason = null;
    }

    void acceptForCollection() {
        status = Status.PENDING_COLLECTION;
    }

    void fail(String reason) {
        status = Status.FAILED;
        failureReason = reason == null ? "Payment failed" : truncate(reason);
    }

    void refund() {
        status = Status.REFUNDED;
    }

    private static String truncate(String s) {
        return s.length() > 255 ? s.substring(0, 255) : s;
    }
}
