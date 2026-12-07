package com.shopnexus.order.internal;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.shopnexus.cart.CartApi;
import com.shopnexus.catalog.CatalogApi;
import com.shopnexus.catalog.ProductSnapshot;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.order.OrderStatus;
import com.shopnexus.order.web.dto.CheckoutRequest;
import com.shopnexus.order.web.dto.CheckoutResponse;
import com.shopnexus.order.web.dto.OrderDto;
import com.shopnexus.payment.PaymentApi;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.security.AuthenticatedUser;

/**
 * Checkout saga:
 * <ol>
 * <li>TX 1 — price the server-side cart, persist the order (PENDING_PAYMENT) and reserve stock atomically</li>
 * <li>start the payment (outside TX 1, so no DB transaction spans a gateway call)</li>
 * <li>on failure to start the payment: compensate (mark PAYMENT_FAILED, release stock)</li>
 * </ol>
 * The final outcome arrives asynchronously as PaymentCompleted / PaymentFailed (see {@link PaymentEventsListener}).
 */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartApi cart;
    private final CatalogApi catalog;
    private final InventoryApi inventory;
    private final PaymentApi payments;
    private final PricingPolicy pricing;
    private final CommerceProperties props;
    private final OrderRepository orders;
    private final TransactionTemplate tx;
    private final OrderMetrics metrics;

    CheckoutService(CartApi cart, CatalogApi catalog, InventoryApi inventory, PaymentApi payments, PricingPolicy pricing,
            CommerceProperties props, OrderRepository orders, TransactionTemplate tx, OrderMetrics metrics) {
        this.cart = cart;
        this.catalog = catalog;
        this.inventory = inventory;
        this.payments = payments;
        this.pricing = pricing;
        this.props = props;
        this.orders = orders;
        this.tx = tx;
        this.metrics = metrics;
    }

    private record Created(Long id, String orderNumber, java.math.BigDecimal total, String currency,
            com.shopnexus.payment.PaymentMethod method, OrderDto dto) {
    }

    public CheckoutResponse checkout(AuthenticatedUser user, CheckoutRequest req) {
        var order = tx.execute(status -> {
            var o = createOrder(user, req);
            return new Created(o.getId(), o.getOrderNumber(), o.getTotal(), o.getCurrency(), o.getPaymentMethod(),
                    OrderDto.from(o, true));
        });

        PaymentApi.PaymentSession session;
        try {
            session = payments.initiate(new PaymentApi.PaymentRequest(order.id(), order.orderNumber(), user.id(),
                    order.total(), order.currency(), order.method(), user.email(), user.name()));
        } catch (RuntimeException e) {
            log.error("Could not start payment for order {}", order.orderNumber(), e);
            tx.executeWithoutResult(status -> {
                var o = orders.findById(order.id()).orElseThrow();
                o.transitionTo(OrderStatus.PAYMENT_FAILED, "Payment could not be started", "system");
                inventory.release(o.getId());
            });
            throw new BusinessRuleException("payment-unavailable", "Payment service is unavailable, please try again");
        }
        // The order is NOT written again here: the payment outcome (PaymentCompleted / PaymentFailed) may already be
        // confirming it asynchronously — e.g. COD completes immediately. The listener records the payment reference.
        return new CheckoutResponse(order.dto().withPaymentId(session.paymentId()), session);
    }

    private Order createOrder(AuthenticatedUser user, CheckoutRequest req) {
        var lines = cart.lines(user.id());
        if (lines.isEmpty()) throw new BusinessRuleException("empty-cart", "Your cart is empty");

        Map<Long, Integer> quantities = new LinkedHashMap<>();
        lines.forEach(l -> quantities.merge(l.productId(), l.quantity(), Integer::sum));
        var products = catalog.findProducts(quantities.keySet());

        var a = req.address();
        var order = new Order(OrderNumbers.next(), user.id(), user.email(), req.paymentMethod(), props.currency(),
                new ShippingAddress(a.fullName().trim(), a.phone().trim(), a.line1().trim(), a.line2(), a.city().trim(),
                        a.state().trim(), a.pincode().trim()));

        BigDecimal itemsTotal = BigDecimal.ZERO;
        for (var e : quantities.entrySet()) {
            ProductSnapshot p = products.get(e.getKey());
            if (p == null || !p.active()) {
                throw new BusinessRuleException("product-unavailable", "A product in your cart is no longer available");
            }
            order.addItem(p.id(), p.title(), p.imageUrl(), p.price(), e.getValue());
            itemsTotal = itemsTotal.add(p.price().multiply(BigDecimal.valueOf(e.getValue())));
        }
        order.price(pricing.price(itemsTotal));

        var saved = orders.saveAndFlush(order);
        inventory.reserve(saved.getId(), quantities); // throws InsufficientStockException → whole TX rolls back
        metrics.placed(saved);
        log.info("Order {} placed by user {} for {} {}", saved.getOrderNumber(), user.id(), saved.getTotal(),
                saved.getCurrency());
        return saved;
    }
}
