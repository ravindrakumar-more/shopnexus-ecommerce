package com.shopnexus.order.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Immutable snapshot of the delivery address at checkout. */
@Embeddable
public record ShippingAddress(
        @Column(name = "ship_full_name", nullable = false, length = 150) String fullName,
        @Column(name = "ship_phone", nullable = false, length = 20) String phone,
        @Column(name = "ship_line1", nullable = false) String line1,
        @Column(name = "ship_line2") String line2,
        @Column(name = "ship_city", nullable = false, length = 100) String city,
        @Column(name = "ship_state", nullable = false, length = 100) String state,
        @Column(name = "ship_pincode", nullable = false, length = 10) String pincode) {
}
