package com.shopnexus.catalog;

/** Published whenever a product is created, updated, deactivated or re-rated (used e.g. to refresh the search index). */
public record ProductChanged(Long productId) {
}
