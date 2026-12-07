package com.shopnexus.inventory.internal;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.inventory.InsufficientStockException;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.shared.error.BusinessRuleException;

@Service
@Transactional(readOnly = true)
class InventoryService implements InventoryApi {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryItemRepository items;
    private final StockReservationRepository reservations;

    InventoryService(InventoryItemRepository items, StockReservationRepository reservations) {
        this.items = items;
        this.reservations = reservations;
    }

    @Override
    public Map<Long, Integer> availableStock(Collection<Long> productIds) {
        Map<Long, Integer> result = new HashMap<>();
        productIds.forEach(id -> result.put(id, 0));
        items.findByProductIdIn(productIds).forEach(i -> result.put(i.getProductId(), Math.max(0, i.available())));
        return result;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(Long orderId, Map<Long, Integer> quantities) {
        // lock rows in a stable order (by product id) to avoid deadlocks between concurrent checkouts
        new TreeMap<>(quantities).forEach((productId, qty) -> {
            if (items.tryReserve(productId, qty) == 0) {
                throw new InsufficientStockException(productId);
            }
            reservations.save(new StockReservation(orderId, productId, qty));
        });
        log.debug("Reserved stock for order {}: {}", orderId, quantities);
    }

    @Override
    @Transactional
    public void commit(Long orderId) {
        transition(orderId, StockReservation.Status.RESERVED, StockReservation.Status.COMMITTED,
                r -> items.commit(r.getProductId(), r.getQuantity()));
    }

    @Override
    @Transactional
    public void release(Long orderId) {
        transition(orderId, StockReservation.Status.RESERVED, StockReservation.Status.RELEASED,
                r -> items.release(r.getProductId(), r.getQuantity()));
    }

    @Override
    @Transactional
    public void restock(Long orderId) {
        // a cancelled order may still be only reserved (e.g. COD before dispatch) or already committed
        release(orderId);
        transition(orderId, StockReservation.Status.COMMITTED, StockReservation.Status.RETURNED,
                r -> items.restock(r.getProductId(), r.getQuantity()));
    }

    @Override
    @Transactional
    public void setOnHand(Long productId, int onHand) {
        if (onHand < 0) throw new BusinessRuleException("invalid-stock", "Stock cannot be negative");
        var item = items.findById(productId).orElseGet(() -> new InventoryItem(productId, 0));
        try {
            item.setOnHand(onHand);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("invalid-stock", e.getMessage());
        }
        items.save(item);
    }

    @Override
    public List<StockLevel> lowStock(int limit) {
        return items.findLowStock(PageRequest.of(0, limit)).stream().map(InventoryService::level).toList();
    }

    List<StockLevel> all() {
        return items.findAll(org.springframework.data.domain.Sort.by("productId")).stream().map(InventoryService::level).toList();
    }

    @Transactional
    StockLevel update(Long productId, int onHand, Integer reorderLevel) {
        setOnHand(productId, onHand);
        var item = items.findById(productId).orElseThrow();
        if (reorderLevel != null) item.setReorderLevel(reorderLevel);
        return level(item);
    }

    private void transition(Long orderId, StockReservation.Status from, StockReservation.Status to,
            java.util.function.Consumer<StockReservation> stockChange) {
        // idempotent: only reservations still in the source state are touched (events may be redelivered)
        for (var r : reservations.findByOrderIdAndStatus(orderId, from)) {
            stockChange.accept(r);
            r.moveTo(to);
        }
    }

    private static StockLevel level(InventoryItem i) {
        return new StockLevel(i.getProductId(), i.getOnHand(), i.getReserved(), i.available(), i.getReorderLevel());
    }
}
