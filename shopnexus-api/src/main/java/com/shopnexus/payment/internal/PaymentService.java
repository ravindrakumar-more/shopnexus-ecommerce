package com.shopnexus.payment.internal;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.payment.PaymentApi;
import com.shopnexus.payment.PaymentCompleted;
import com.shopnexus.payment.PaymentFailed;
import com.shopnexus.payment.PaymentMethod;
import com.shopnexus.payment.gateway.PayNexusGateway;
import com.shopnexus.payment.gateway.PayNexusGateway.Intent;
import com.shopnexus.payment.gateway.PayNexusProperties;
import com.shopnexus.payment.gateway.PayNexusSimulatorGateway;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.error.NotFoundException;

@Service
public class PaymentService implements PaymentApi {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final PaymentEventRepository audit;
    private final PayNexusGateway gateway;
    private final PayNexusProperties props;
    private final ApplicationEventPublisher events;

    PaymentService(PaymentRepository payments, PaymentEventRepository audit, PayNexusGateway gateway,
            PayNexusProperties props, ApplicationEventPublisher events) {
        this.payments = payments;
        this.audit = audit;
        this.gateway = gateway;
        this.props = props;
        this.events = events;
    }

    public record PaymentStatusView(String paymentId, String orderNumber, String method, String status,
            String failureReason) {
    }

    @Override
    @Transactional
    public PaymentSession initiate(PaymentRequest req) {
        var existing = payments.findByOrderId(req.orderId());
        if (existing.isPresent()) return session(existing.get()); // idempotent per order

        var payment = payments.save(new Payment(req.orderId(), req.orderNumber(), req.userId(), req.method(),
                req.amount(), req.currency(), req.customerEmail(), req.customerName()));
        record(payment, "CREATED", req.method() + " " + req.amount() + " " + req.currency());

        if (req.method() == PaymentMethod.COD) {
            payment.acceptForCollection();
            record(payment, "COD_ACCEPTED", null);
            events.publishEvent(completed(payment));
            return session(payment);
        }

        Intent intent = gateway.createIntent(new PayNexusGateway.CreateIntent(payment.amountMinor(), req.currency(),
                req.orderNumber(), req.customerEmail(), payment.getPublicId().toString(), props.returnUrl()));
        payment.attachIntent(intent.id(), intent.clientSecret(), intent.checkoutUrl());
        record(payment, "INTENT_CREATED", intent.id());
        return session(payment);
    }

    /**
     * Called when the shopper returns from the PayNexus sheet. The outcome is always re-read from the gateway.
     * In simulator mode {@code simulateApproval} drives the sandbox outcome.
     */
    @Transactional
    public PaymentStatusView confirm(UUID publicId, Long userId, Boolean simulateApproval) {
        var payment = payments.findByPublicId(publicId).filter(p -> p.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Payment", publicId));
        if (payment.getMethod() != PaymentMethod.PAYNEXUS) {
            throw new BusinessRuleException("not-online-payment", "Only online payments can be confirmed");
        }
        if (gateway instanceof PayNexusSimulatorGateway sim && !payment.isFinal()) {
            sim.complete(payment.getGatewayRef(), simulateApproval == null || simulateApproval);
        }
        sync(payment, gateway.retrieveIntent(payment.getGatewayRef()), "CLIENT_CONFIRM");
        return view(payment);
    }

    /** Webhook path: gateway pushes an intent update. Idempotent. */
    @Transactional
    public void onGatewayUpdate(String intentId) {
        payments.findByGatewayRef(intentId).ifPresentOrElse(
                p -> sync(p, gateway.retrieveIntent(intentId), "WEBHOOK"),
                () -> log.warn("Webhook for unknown PayNexus intent {}", intentId));
    }

    @Transactional(readOnly = true)
    public PaymentStatusView status(UUID publicId, Long userId) {
        return payments.findByPublicId(publicId).filter(p -> p.getUserId().equals(userId)).map(PaymentService::view)
                .orElseThrow(() -> new NotFoundException("Payment", publicId));
    }

    @Override
    @Transactional
    public void refundForOrder(Long orderId, String reason) {
        payments.findByOrderId(orderId).ifPresent(p -> {
            if (p.getStatus() == Payment.Status.SUCCEEDED && p.getMethod() == PaymentMethod.PAYNEXUS) {
                gateway.refund(p.getGatewayRef(), p.amountMinor(), reason);
                p.refund();
                record(p, "REFUNDED", reason);
            } else if (p.getStatus() == Payment.Status.CREATED || p.getStatus() == Payment.Status.PENDING_COLLECTION) {
                p.fail("Order cancelled: " + reason);
                record(p, "VOIDED", reason);
            }
        });
    }

    private void sync(Payment payment, Intent intent, String source) {
        if (payment.isFinal()) return; // already settled — duplicate confirm / webhook
        switch (intent.status()) {
            case SUCCEEDED -> {
                payment.succeed();
                record(payment, "SUCCEEDED", source);
                events.publishEvent(completed(payment));
            }
            case FAILED, CANCELLED -> {
                payment.fail(intent.failureReason());
                record(payment, "FAILED", source + ": " + intent.failureReason());
                events.publishEvent(new PaymentFailed(payment.getPublicId().toString(), payment.getOrderId(),
                        payment.getOrderNumber(), payment.getFailureReason(), payment.getCustomerEmail(),
                        payment.getCustomerName()));
            }
            default -> record(payment, "PENDING", source + ": " + intent.status());
        }
    }

    private static PaymentCompleted completed(Payment p) {
        return new PaymentCompleted(p.getPublicId().toString(), p.getOrderId(), p.getOrderNumber(), p.getMethod(),
                p.getGatewayRef(), p.getAmount());
    }

    private void record(Payment p, String type, String detail) {
        audit.save(new PaymentEvent(p.getId(), type, detail));
    }

    private PaymentSession session(Payment p) {
        return new PaymentSession(p.getPublicId().toString(), p.getMethod(), p.getStatus().name(), p.getGatewayRef(),
                p.getClientSecret(), p.getCheckoutUrl(), gateway.isSimulator());
    }

    private static PaymentStatusView view(Payment p) {
        return new PaymentStatusView(p.getPublicId().toString(), p.getOrderNumber(), p.getMethod().name(),
                p.getStatus().name(), p.getFailureReason());
    }
}
