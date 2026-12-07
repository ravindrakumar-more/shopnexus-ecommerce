package com.shopnexus.inventory.internal;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    List<InventoryItem> findByProductIdIn(Collection<Long> productIds);

    /* Bulk updates flush pending changes but deliberately do NOT clear the persistence context: callers (e.g. the
     * order module) hold managed entities in the same transaction. InventoryItem rows are never loaded and updated
     * in the same transaction as these statements. */

    /** Atomic, race-free reservation: succeeds (returns 1) only if enough sellable stock remains. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            update inventory.inventory_items
               set reserved = reserved + :qty, updated_at = now(), version = version + 1
             where product_id = :productId and on_hand - reserved >= :qty
            """, nativeQuery = true)
    int tryReserve(Long productId, int qty);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            update inventory.inventory_items
               set reserved = reserved - :qty, on_hand = on_hand - :qty, updated_at = now(), version = version + 1
             where product_id = :productId
            """, nativeQuery = true)
    int commit(Long productId, int qty);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            update inventory.inventory_items
               set reserved = greatest(reserved - :qty, 0), updated_at = now(), version = version + 1
             where product_id = :productId
            """, nativeQuery = true)
    int release(Long productId, int qty);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            update inventory.inventory_items
               set on_hand = on_hand + :qty, updated_at = now(), version = version + 1
             where product_id = :productId
            """, nativeQuery = true)
    int restock(Long productId, int qty);

    @Query("select i from InventoryItem i where i.onHand - i.reserved <= i.reorderLevel order by (i.onHand - i.reserved)")
    List<InventoryItem> findLowStock(Pageable pageable);
}
