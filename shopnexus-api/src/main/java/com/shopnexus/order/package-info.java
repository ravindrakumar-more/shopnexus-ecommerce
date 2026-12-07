/**
 * Orders: checkout orchestration (cart → pricing → stock reservation → payment), the order state machine and
 * order history. Owns the {@code ordering} schema. Publishes {@link com.shopnexus.order.OrderConfirmed} and
 * {@link com.shopnexus.order.OrderStatusChanged}.
 */
@ApplicationModule(displayName = "Order")
package com.shopnexus.order;

import org.springframework.modulith.ApplicationModule;
