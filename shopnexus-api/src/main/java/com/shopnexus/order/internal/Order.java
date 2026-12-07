package com.shopnexus.order.internal;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.shopnexus.order.OrderStatus;
import com.shopnexus.payment.PaymentMethod;
import com.shopnexus.shared.error.BusinessRuleException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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

import org.hibernate.annotations.UpdateTimestamp;

/** Order aggregate root: owns its items and status history and enforces the status state machine. */
@Entity
@Table(name = "orders", schema = "ordering")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 20)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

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

    @Embedded
    private ShippingAddress shippingAddress;

    @Column(name = "customer_email", length = 320)
    private String customerEmail;

    @Column(name = "payment_ref", length = 64)
    private String paymentRef;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt")
    private List<OrderStatusHistory> history = new ArrayList<>();

    Order(String orderNumber, Long userId, String customerEmail, PaymentMethod method, String currency,
            ShippingAddress address) {
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.customerEmail = customerEmail;
        this.paymentMethod = method;
        this.currency = currency;
        this.shippingAddress = address;
        this.status = OrderStatus.PENDING_PAYMENT;
        this.placedAt = Instant.now();
        this.discount = BigDecimal.ZERO;
        this.history.add(new OrderStatusHistory(this, status, "Order placed", "customer"));
    }

    void addItem(Long productId, String title, String imageUrl, BigDecimal unitPrice, int qty) {
        items.add(new OrderItem(this, productId, title, imageUrl, unitPrice, qty));
    }

    void price(PricingPolicy.Totals totals) {
        this.itemsTotal = totals.itemsTotal();
        this.deliveryFee = totals.deliveryFee();
        this.discount = totals.discount();
        this.total = totals.total();
    }

    void attachPayment(String paymentRef) {
        this.paymentRef = paymentRef;
    }

    /** Moves to {@code target} if the transition is legal; returns the previous status. */
    OrderStatus transitionTo(OrderStatus target, String note, String actor) {
        if (!status.canMoveTo(target)) {
            throw new BusinessRuleException("illegal-status-transition",
                    "Order %s cannot move from %s to %s".formatted(orderNumber, status, target));
        }
        var previous = status;
        status = target;
        history.add(new OrderStatusHistory(this, target, note, actor));
        return previous;
    }
}
