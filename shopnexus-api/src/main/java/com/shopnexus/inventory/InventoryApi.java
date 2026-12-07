package com.shopnexus.inventory;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Public API of the inventory module. */
public interface InventoryApi {

    /** Sellable quantity (on hand − reserved) per product; products without a stock record map to 0. */
    Map<Long, Integer> availableStock(Collection<Long> productIds);

    default int availableStock(Long productId) {
        return availableStock(List.of(productId)).getOrDefault(productId, 0);
    }

    /**
     * Reserves stock for every line of an order, all-or-nothing. Must run inside the caller's transaction.
     *
     * @throws InsufficientStockException if any line cannot be satisfied
     */
    void reserve(Long orderId, Map<Long, Integer> quantities);

    /** Order paid: reserved units leave the warehouse (on hand and reserved both decrease). */
    void commit(Long orderId);

    /** Order abandoned / payment failed: reserved units become sellable again. */
    void release(Long orderId);

    /** Committed order cancelled: units are put back on hand. */
    void restock(Long orderId);

    /** Creates or overwrites the on-hand quantity of a product (admin / product creation). */
    void setOnHand(Long productId, int onHand);

    List<StockLevel> lowStock(int limit);

    record StockLevel(Long productId, int onHand, int reserved, int available, int reorderLevel) {
    }
}
