package com.shopnexus.inventory;

import com.shopnexus.shared.error.BusinessRuleException;

public class InsufficientStockException extends BusinessRuleException {

    private final Long productId;

    public InsufficientStockException(Long productId) {
        super("insufficient-stock", "Not enough stock for product " + productId);
        this.productId = productId;
    }

    public Long getProductId() {
        return productId;
    }
}
