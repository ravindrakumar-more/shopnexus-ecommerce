package com.shopnexus.order.internal;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.cart.CartApi;
import com.shopnexus.identity.IdentityApi;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.order.OrderApi;
import com.shopnexus.order.OrderConfirmed;
import com.shopnexus.order.OrderStatus;
import com.shopnexus.order.OrderStatusChanged;
import com.shopnexus.order.web.dto.OrderDto;
import com.shopnexus.payment.PaymentApi;
import com.shopnexus.payment.PaymentCompleted;
import com.shopnexus.payment.PaymentFailed;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

@Service
@Transactional(readOnly = true)
public class OrderService implements OrderApi {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final InventoryApi inventory;
    private final CartApi cart;
    private final PaymentApi payments;
    private final IdentityApi identity;
    private final ApplicationEventPublisher events;
    private final OrderMetrics metrics;

    OrderService(OrderRepository orders, InventoryApi inventory, CartApi cart, PaymentApi payments,
            IdentityApi identity, ApplicationEventPublisher events, OrderMetrics metrics) {
        this.orders = orders;
        this.inventory = inventory;
        this.cart = cart;
        this.payments = payments;
        this.identity = identity;
        this.events = events;
        this.metrics = metrics;
    }

    /* ---------------- queries ---------------- */

    public PageResponse<OrderDto> myOrders(Long userId, int page, int size) {
        return PageResponse.of(orders.findByUserIdOrderByPlacedAtDesc(userId, PageRequest.of(page, Math.min(size, 50))),
                o -> OrderDto.from(o, false));
    }

    public OrderDto myOrder(AuthenticatedUser user, String orderNumber) {
        return OrderDto.from(owned(user, orderNumber), true);
    }

    public PageResponse<OrderDto> adminSearch(OrderStatus status, String q, int page, int size) {
        return PageResponse.of(orders.adminSearch(status, q == null || q.isBlank() ? null : q.trim(),
                PageRequest.of(page, Math.min(size, 100))), o -> OrderDto.from(o, false));
    }

    public OrderDto adminGet(String orderNumber) {
        return OrderDto.from(byNumber(orderNumber), true);
    }

    @Override
    public OrderStats stats(int days) {
        var byStatus = new EnumMap<OrderStatus, Long>(OrderStatus.class);
        Arrays.stream(OrderStatus.values()).forEach(s -> byStatus.put(s, 0L));
        orders.countByStatus().forEach(c -> byStatus.put(c.getStatus(), c.getCount()));
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        var revenue = orders.revenue(Arrays.stream(OrderStatus.values()).filter(OrderStatus::countsAsRevenue).toList());
        var daily = orders.dailyRevenue(Instant.now().minus(Duration.ofDays(days))).stream()
                .map(r -> new DailyRevenue(toLocalDate(r[0]), ((Number) r[1]).longValue(),
                        new BigDecimal(r[2].toString())))
                .toList();
        return new OrderStats(total, revenue, byStatus, daily);
    }

    /** Native date columns come back as LocalDate (Hibernate 7) or java.sql.Date depending on the driver path. */
    private static java.time.LocalDate toLocalDate(Object value) {
        return value instanceof Date d ? d.toLocalDate() : (java.time.LocalDate) value;
    }

    /* ---------------- commands ---------------- */

    /** PaymentCompleted → CONFIRMED; commits stock, empties the cart, announces OrderConfirmed. Idempotent. */
    @Transactional
    public void onPaymentCompleted(PaymentCompleted e) {
        var order = orders.findById(e.orderId()).orElseThrow(() -> new NotFoundException("Order", e.orderId()));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            if (order.getStatus() == OrderStatus.CANCELLED) {
                // paid after the payment window closed: give the money back
                log.warn("Payment arrived for cancelled order {} — refunding", order.getOrderNumber());
                payments.refundForOrder(order.getId(), "Order was cancelled before payment completed");
            }
            return;
        }
        order.attachPayment(e.paymentId());
        order.transitionTo(OrderStatus.CONFIRMED,
                e.method().name().equals("COD") ? "Cash on delivery accepted" : "Payment received", "system");
        inventory.commit(order.getId());
        cart.clear(order.getUserId());
        events.publishEvent(confirmed(order));
        metrics.confirmed(order);
    }

    @Transactional
    public void onPaymentFailed(PaymentFailed e) {
        orders.findById(e.orderId()).filter(o -> o.getStatus() == OrderStatus.PENDING_PAYMENT).ifPresent(o -> {
            o.attachPayment(e.paymentId());
            o.transitionTo(OrderStatus.PAYMENT_FAILED, e.reason(), "system");
            inventory.release(o.getId());
            metrics.paymentFailed(o);
        });
    }

    @Transactional
    public OrderDto cancelByCustomer(AuthenticatedUser user, String orderNumber, String reason) {
        var order = owned(user, orderNumber);
        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new BusinessRuleException("not-cancellable", "Shipped orders can no longer be cancelled");
        }
        cancel(order, reason == null || reason.isBlank() ? "Cancelled by customer" : "Cancelled by customer: " + reason,
                user.subject());
        return OrderDto.from(order, true);
    }

    @Transactional
    public OrderDto adminChangeStatus(String orderNumber, OrderStatus target, String note, String actor) {
        var order = byNumber(orderNumber);
        if (target == OrderStatus.CANCELLED) {
            cancel(order, note == null ? "Cancelled by ShopNexus" : note, actor);
        } else {
            var from = order.transitionTo(target, note, actor);
            events.publishEvent(changed(order, from, target, note));
        }
        return OrderDto.from(order, true);
    }

    /** Cancels unpaid online orders whose payment window has passed. */
    @Transactional
    public void expire(Long orderId) {
        orders.findById(orderId).filter(o -> o.getStatus() == OrderStatus.PENDING_PAYMENT).ifPresent(o -> {
            o.transitionTo(OrderStatus.CANCELLED, "Payment not completed in time", "system");
            inventory.release(o.getId());
            payments.refundForOrder(o.getId(), "Payment window expired");
        });
    }

    private void cancel(Order order, String note, String actor) {
        var from = order.transitionTo(OrderStatus.CANCELLED, note, actor);
        metrics.cancelled(order);
        inventory.restock(order.getId());
        payments.refundForOrder(order.getId(), note);
        if (from != OrderStatus.PENDING_PAYMENT) {
            events.publishEvent(changed(order, from, OrderStatus.CANCELLED, note));
        }
    }

    private Order owned(AuthenticatedUser user, String orderNumber) {
        return orders.findByOrderNumber(orderNumber).filter(o -> o.getUserId().equals(user.id()))
                .orElseThrow(() -> new NotFoundException("Order", orderNumber));
    }

    private Order byNumber(String orderNumber) {
        return orders.findByOrderNumber(orderNumber).orElseThrow(() -> new NotFoundException("Order", orderNumber));
    }

    private String customerName(Order o) {
        return identity.findUser(o.getUserId()).map(u -> u.fullName()).orElse(o.getShippingAddress().fullName());
    }

    private OrderStatusChanged changed(Order o, OrderStatus from, OrderStatus to, String note) {
        return new OrderStatusChanged(o.getId(), o.getOrderNumber(), o.getUserId(), o.getCustomerEmail(),
                customerName(o), from, to, note);
    }

    private OrderConfirmed confirmed(Order o) {
        var a = o.getShippingAddress();
        List<OrderConfirmed.Line> lines = o.getItems().stream().map(i -> new OrderConfirmed.Line(i.getProductId(),
                i.getProductTitle(), i.getImageUrl(), i.getUnitPrice(), i.getQuantity())).toList();
        return new OrderConfirmed(o.getId(), o.getOrderNumber(), o.getUserId(), o.getCustomerEmail(), customerName(o),
                o.getPaymentMethod().name(), o.getPaymentRef(), o.getCurrency(), o.getItemsTotal(), o.getDeliveryFee(),
                o.getDiscount(), o.getTotal(), o.getPlacedAt(), lines,
                new OrderConfirmed.Address(a.fullName(), a.phone(), a.line1(), a.line2(), a.city(), a.state(), a.pincode()));
    }
}
