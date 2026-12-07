package com.shopnexus.catalog.web.dto;

import java.math.BigDecimal;
import java.util.List;

/** Product as the storefront sees it. {@code stock} is live (never cached); everything else is cacheable. */
public record ProductDto(String id, String sku, String title, String brand, String category, String categoryLabel,
        BigDecimal price, BigDecimal mrp, BigDecimal rating, int ratingCount, int stock, List<String> images,
        String description, List<String> highlights, String badge, boolean active) {

    public ProductDto withStock(int stock) {
        return new ProductDto(id, sku, title, brand, category, categoryLabel, price, mrp, rating, ratingCount, stock,
                images, description, highlights, badge, active);
    }
}
