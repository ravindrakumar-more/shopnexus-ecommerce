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
import com.shopnexus.payment.gateway.PayNexusGateway.Session;
import com.shopnexus.payment.gateway.WebhookSignatureVerifier;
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
    private final WebhookSignatureVerifier signatures;

    PaymentService(PaymentRepository payments, PaymentEventRepository audit, PayNexusGateway gateway,
            PayNexusProperties props, ApplicationEventPublisher events, WebhookSignatureVerifier signatures) {
        this.payments = payments;
        this.audit = audit;
        this.gateway = gateway;
        this.props = props;
        this.events = events;
        this.signatures = signatures;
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

        Session session = gateway.createSession(new PayNexusGateway.CreateSession(req.amount(), req.currency(),
                req.orderNumber(), "ShopNexus order " + req.orderNumber(), req.customerEmail(), props.callbackUrl(),
                payment.getPublicId().toString()));
        payment.attachSession(session.id(), session.checkoutUrl());
        record(payment, "SESSION_CREATED", session.id());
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
        sync(payment, gateway.retrieveSession(payment.getGatewayRef()), "CLIENT_CONFIRM");
        return view(payment);
    }

    public record CallbackParams(String sessionId, String paymentId, String orderId, String status, String signature) {
    }

    /**
     * Shopper is back from the PayNexus hosted checkout. The redirect's signature is verified, then the outcome is
     * re-read server-to-server (the redirect alone never fulfils an order).
     */
    @Transactional
    public PaymentStatusView handleCallback(CallbackParams cb, Long userId) {
        if (!signatures.verifyCallback(cb.sessionId(), cb.paymentId(), cb.orderId(), cb.status(), cb.signature())) {
            throw new BusinessRuleException("invalid-signature", "Payment callback signature is invalid");
        }
        var payment = payments.findByGatewayRef(cb.sessionId()).filter(p -> p.getUserId().equals(userId))
                .filter(p -> p.getOrderNumber().equals(cb.orderId()))
                .orElseThrow(() -> new NotFoundException("Payment session", cb.sessionId()));
        var session = gateway.retrieveSession(cb.sessionId());
        if (session.status() == PayNexusGateway.Status.PENDING && !"SUCCESS".equals(cb.status())) {
            // customer gave up on the hosted page (FAILED / CANCELLED) while the session is still open
            session = new Session(session.id(), PayNexusGateway.Status.CANCELLED, null, null, null,
                    "FAILED".equals(cb.status()) ? "Payment failed at PayNexus" : "Payment cancelled by customer");
        }
        sync(payment, session, "CALLBACK");
        return view(payment);
    }

    /** Webhook path: PayNexus pushes a session/payment update. Idempotent (re-reads the session). */
    @Transactional
    public void onGatewayUpdate(String sessionId) {
        payments.findByGatewayRef(sessionId).ifPresentOrElse(
                p -> sync(p, gateway.retrieveSession(sessionId), "WEBHOOK"),
                () -> log.warn("Webhook for unknown PayNexus session {}", sessionId));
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
                gateway.refund(p.getGatewayPaymentId(), null, reason); // null = refund the remaining amount
                p.refund();
                record(p, "REFUNDED", reason);
            } else if (p.getStatus() == Payment.Status.CREATED || p.getStatus() == Payment.Status.PENDING_COLLECTION) {
                p.fail("Order cancelled: " + reason);
                record(p, "VOIDED", reason);
            }
        });
    }

    private void sync(Payment payment, Session session, String source) {
        if (payment.isFinal()) return; // already settled — duplicate confirm / callback / webhook
        switch (session.status()) {
            case SUCCEEDED -> {
                if (session.paidAmount() != null && session.paidAmount().compareTo(payment.getAmount()) != 0) {
                    payment.fail("Amount mismatch: paid " + session.paidAmount() + ", expected " + payment.getAmount());
                    record(payment, "AMOUNT_MISMATCH", source + " payment " + session.paymentId());
                    events.publishEvent(failed(payment));
                    return;
                }
                payment.succeed(session.paymentId());
                record(payment, "SUCCEEDED", source + " payment " + session.paymentId());
                events.publishEvent(completed(payment));
            }
            case FAILED, CANCELLED, EXPIRED -> {
                payment.fail(session.failureReason());
                record(payment, "FAILED", source + ": " + session.failureReason());
                events.publishEvent(failed(payment));
            }
            case PENDING -> record(payment, "PENDING", source);
        }
    }

    private static PaymentFailed failed(Payment p) {
        return new PaymentFailed(p.getPublicId().toString(), p.getOrderId(), p.getOrderNumber(), p.getFailureReason(),
                p.getCustomerEmail(), p.getCustomerName());
    }

    private static PaymentCompleted completed(Payment p) {
        return new PaymentCompleted(p.getPublicId().toString(), p.getOrderId(), p.getOrderNumber(), p.getMethod(),
                p.getGatewayPaymentId() != null ? p.getGatewayPaymentId() : p.getGatewayRef(), p.getAmount());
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
