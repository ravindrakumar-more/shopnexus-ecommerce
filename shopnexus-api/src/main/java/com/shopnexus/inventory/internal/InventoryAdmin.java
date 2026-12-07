package com.shopnexus.inventory.internal;

import java.util.List;

import org.springframework.stereotype.Component;

import com.shopnexus.inventory.InventoryApi.StockLevel;

/** Module-internal facade for the admin web layer. */
@Component
public class InventoryAdmin {

    private final InventoryService service;

    InventoryAdmin(InventoryService service) {
        this.service = service;
    }

    public List<StockLevel> all() {
        return service.all();
    }

    public StockLevel update(Long productId, int onHand, Integer reorderLevel) {
        return service.update(productId, onHand, reorderLevel);
    }
}
