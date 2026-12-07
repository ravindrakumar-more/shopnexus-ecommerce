package com.shopnexus.payment.gateway;

import java.math.BigDecimal;

/**
 * Port to the PayNexus Payment Gateway API ({@code /gateway/v1}, see PayNexus docs/api/PAYMENT_GATEWAY_API.md).
 * Adapters: {@link PayNexusHttpGateway} (real API) and {@link PayNexusSimulatorGateway} (in-process sandbox).
 * <p>
 * Flow: create a checkout session → customer pays on the hosted {@code checkoutUrl} → PayNexus redirects to the
 * callback URL with a signed result and/or sends a webhook → the server re-reads the session/payment.
 */
public interface PayNexusGateway {

    Session createSession(CreateSession request);

    /** Authoritative state of a checkout session (and its payment, once one exists). */
    Session retrieveSession(String sessionId);

    void refund(String paymentId, BigDecimal amount, String reason);

    boolean isSimulator();

    /** @param amount rupees with at most two decimals; {@code orderId} must be unique per merchant */
    record CreateSession(BigDecimal amount, String currency, String orderId, String description, String customerEmail,
            String callbackUrl, String idempotencyKey) {
    }

    enum Status { PENDING, SUCCEEDED, FAILED, CANCELLED, EXPIRED }

    record Session(String id, Status status, String checkoutUrl, String paymentId, BigDecimal paidAmount,
            String failureReason) {
    }
}
