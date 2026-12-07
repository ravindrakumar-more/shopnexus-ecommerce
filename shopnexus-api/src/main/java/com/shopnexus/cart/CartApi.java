package com.shopnexus.cart;

import java.util.List;

/** Public API of the cart module. */
public interface CartApi {

    List<CartLine> lines(Long userId);

    void clear(Long userId);

    record CartLine(Long productId, int quantity) {
    }
}
