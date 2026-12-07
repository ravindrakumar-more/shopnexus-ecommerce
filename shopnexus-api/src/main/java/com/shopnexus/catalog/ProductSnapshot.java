package com.shopnexus.catalog;

import java.math.BigDecimal;

/** The facts other modules need about a product at a point in time (e.g. for pricing an order). */
public record ProductSnapshot(Long id, String sku, String title, String imageUrl, BigDecimal price, BigDecimal mrp,
        boolean active) {
}
