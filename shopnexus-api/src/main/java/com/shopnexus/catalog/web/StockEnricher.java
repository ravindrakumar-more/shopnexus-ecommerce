package com.shopnexus.catalog.web;

import org.springframework.stereotype.Component;

import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.shared.web.PageResponse;

/** Adds live stock to (cached) product DTOs with a single batched inventory lookup. */
@Component
class StockEnricher {

    private final InventoryApi inventory;

    StockEnricher(InventoryApi inventory) {
        this.inventory = inventory;
    }

    ProductDto enrich(ProductDto p) {
        return p.withStock(inventory.availableStock(Long.valueOf(p.id())));
    }

    PageResponse<ProductDto> enrich(PageResponse<ProductDto> page) {
        var ids = page.items().stream().map(p -> Long.valueOf(p.id())).toList();
        var levels = inventory.availableStock(ids);
        var items = page.items().stream().map(p -> p.withStock(levels.getOrDefault(Long.valueOf(p.id()), 0))).toList();
        return new PageResponse<>(items, page.total(), page.page(), page.size());
    }
}
