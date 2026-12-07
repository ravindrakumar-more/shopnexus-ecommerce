package com.shopnexus.inventory.internal;

import java.time.Instant;

import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "inventory_items", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
class InventoryItem {

    @Id
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    @Column(nullable = false)
    private int reserved;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel = 10;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    InventoryItem(Long productId, int onHand) {
        this.productId = productId;
        this.onHand = onHand;
    }

    int available() {
        return onHand - reserved;
    }

    void setOnHand(int onHand) {
        if (onHand < reserved) {
            throw new IllegalArgumentException("On-hand cannot drop below reserved units (" + reserved + ")");
        }
        this.onHand = onHand;
    }

    void setReorderLevel(int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }
}
