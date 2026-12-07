package com.shopnexus.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** Public API of the catalog module. */
public interface CatalogApi {

    Optional<ProductSnapshot> findProduct(Long productId);

    /** Snapshots of the given products keyed by id; unknown ids are absent. */
    Map<Long, ProductSnapshot> findProducts(Collection<Long> productIds);

    long countActiveProducts();
}
