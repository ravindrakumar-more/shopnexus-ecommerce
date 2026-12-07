package com.shopnexus.inventory.web;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.inventory.InventoryApi.StockLevel;
import com.shopnexus.inventory.internal.InventoryAdmin;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/admin/inventory")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Inventory")
class AdminInventoryController {

    private final InventoryAdmin inventory;

    AdminInventoryController(InventoryAdmin inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    List<StockLevel> all() {
        return inventory.all();
    }

    record StockUpdate(@NotNull @Min(0) @Max(1_000_000) Integer onHand, @Min(0) Integer reorderLevel) {
    }

    @PutMapping("/{productId}")
    StockLevel update(@PathVariable Long productId, @Valid @RequestBody StockUpdate body) {
        return inventory.update(productId, body.onHand(), body.reorderLevel());
    }
}
