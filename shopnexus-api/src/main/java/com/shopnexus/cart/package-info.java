/** Shopping cart per signed-in user (PostgreSQL, cached in Redis). Owns the {@code cart} schema. */
@ApplicationModule(displayName = "Cart")
package com.shopnexus.cart;

import org.springframework.modulith.ApplicationModule;
