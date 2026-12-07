package com.shopnexus.payment.gateway;

/**
 * Port to the PayNexus payment gateway. Amounts are in minor units (paise).
 * Adapters: {@link PayNexusHttpGateway} (real API) and {@link PayNexusSimulatorGateway} (sandbox, no network).
 */
public interface PayNexusGateway {

    Intent createIntent(CreateIntent request);

    /** Authoritative status from the gateway; the browser's word is never trusted. */
    Intent retrieveIntent(String intentId);

    void refund(String intentId, long amountMinor, String reason);

    boolean isSimulator();

    record CreateIntent(long amountMinor, String currency, String reference, String customerEmail,
            String idempotencyKey, String returnUrl) {
    }

    enum Status { REQUIRES_ACTION, PROCESSING, SUCCEEDED, FAILED, CANCELLED }

    record Intent(String id, Status status, String clientSecret, String checkoutUrl, String failureReason) {
    }
}
