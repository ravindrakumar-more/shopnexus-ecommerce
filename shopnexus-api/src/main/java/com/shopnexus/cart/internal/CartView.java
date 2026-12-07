package com.shopnexus.cart.internal;

import java.util.List;

/** Cart as returned to the UI (and cached). */
public record CartView(List<Item> items, int count) {

    public record Item(String productId, int qty) {
    }

    static CartView of(Cart cart) {
        var items = cart.getItems().stream().map(i -> new Item(String.valueOf(i.getProductId()), i.getQuantity())).toList();
        return new CartView(items, items.stream().mapToInt(Item::qty).sum());
    }

    static CartView empty() {
        return new CartView(List.of(), 0);
    }
}
