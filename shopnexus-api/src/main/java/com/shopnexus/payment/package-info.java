/**
 * Payments: PayNexus online payments and cash-on-delivery. Owns the {@code payment} schema. Talks to the gateway
 * through the {@code PayNexusGateway} port (HTTP adapter or built-in sandbox simulator) and announces outcomes
 * with {@link com.shopnexus.payment.PaymentCompleted} / {@link com.shopnexus.payment.PaymentFailed}.
 */
@ApplicationModule(displayName = "Payment")
package com.shopnexus.payment;

import org.springframework.modulith.ApplicationModule;
