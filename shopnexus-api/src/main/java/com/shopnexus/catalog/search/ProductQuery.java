package com.shopnexus.catalog.search;

import java.math.BigDecimal;

/** Normalised storefront query; its {@code toString()} is used as the cache key. */
public record ProductQuery(String q, String category, Sort sort, BigDecimal minPrice, BigDecimal maxPrice,
        BigDecimal minRating, int page, int size) {

    public enum Sort {
        RELEVANCE, PRICE_ASC, PRICE_DESC, RATING, DISCOUNT, NEWEST;

        public static Sort parse(String s) {
            if (s == null || s.isBlank()) return RELEVANCE;
            return switch (s.toLowerCase()) {
                case "price-asc" -> PRICE_ASC;
                case "price-desc" -> PRICE_DESC;
                case "rating" -> RATING;
                case "discount" -> DISCOUNT;
                case "newest" -> NEWEST;
                default -> RELEVANCE;
            };
        }
    }

    public ProductQuery {
        q = q == null || q.isBlank() ? null : q.trim().toLowerCase();
        category = category == null || category.isBlank() || "all".equalsIgnoreCase(category) ? null : category.toLowerCase();
        sort = sort == null ? Sort.RELEVANCE : sort;
        page = Math.max(page, 0);
        size = size <= 0 ? 24 : Math.min(size, 100);
    }
}
