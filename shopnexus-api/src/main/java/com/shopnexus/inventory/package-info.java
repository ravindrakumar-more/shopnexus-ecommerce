/**
 * Inventory: on-hand stock per product and order reservations (reserve → commit / release / return).
 * Owns the {@code inventory} schema. Stock changes are atomic conditional updates, so overselling is impossible
 * even under concurrent checkouts.
 */
@ApplicationModule(displayName = "Inventory")
package com.shopnexus.inventory;

import org.springframework.modulith.ApplicationModule;
