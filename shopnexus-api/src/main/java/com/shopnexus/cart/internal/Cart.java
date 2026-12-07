package com.shopnexus.cart.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.shopnexus.shared.persistence.AuditedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "carts", schema = "cart")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class Cart extends AuditedEntity {

    static final int MAX_QTY_PER_LINE = 10;
    static final int MAX_LINES = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("addedAt")
    private List<CartItem> items = new ArrayList<>();

    Cart(Long userId) {
        this.userId = userId;
    }

    Optional<CartItem> item(Long productId) {
        return items.stream().filter(i -> i.getProductId().equals(productId)).findFirst();
    }

    /** Sets the absolute quantity of a line; 0 removes it. Quantities are capped at {@link #MAX_QTY_PER_LINE}. */
    void setQuantity(Long productId, int quantity) {
        int qty = Math.min(quantity, MAX_QTY_PER_LINE);
        var existing = item(productId);
        if (qty <= 0) {
            existing.ifPresent(items::remove);
        } else if (existing.isPresent()) {
            existing.get().setQuantity(qty);
        } else {
            if (items.size() >= MAX_LINES) throw new IllegalStateException("Cart is full");
            items.add(new CartItem(this, productId, qty));
        }
    }

    void clear() {
        items.clear();
    }
}
