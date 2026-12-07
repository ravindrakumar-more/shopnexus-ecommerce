package com.shopnexus.cart.internal;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.cart.CartApi;
import com.shopnexus.catalog.CatalogApi;
import com.shopnexus.catalog.ProductSnapshot;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.shared.cache.CacheSpec;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.error.NotFoundException;

import tools.jackson.core.type.TypeReference;

@Service
@Transactional(readOnly = true)
public class CartService implements CartApi {

    static final String CACHE = "cart.byUser";

    private final CartRepository carts;
    private final CatalogApi catalog;
    private final InventoryApi inventory;

    CartService(CartRepository carts, CatalogApi catalog, InventoryApi inventory) {
        this.carts = carts;
        this.catalog = catalog;
        this.inventory = inventory;
    }

    @Bean
    static CacheSpec cartCache() {
        return CacheSpec.of(CACHE, Duration.ofHours(1), new TypeReference<CartView>() { });
    }

    @Cacheable(cacheNames = CACHE, key = "#userId")
    public CartView view(Long userId) {
        return carts.findByUserId(userId).map(CartView::of).orElseGet(CartView::empty);
    }

    @Transactional
    @CachePut(cacheNames = CACHE, key = "#userId")
    public CartView setQuantity(Long userId, Long productId, int quantity) {
        if (quantity > 0) validate(productId, quantity);
        var cart = cartFor(userId);
        try {
            cart.setQuantity(productId, quantity);
        } catch (IllegalStateException e) {
            throw new BusinessRuleException("cart-full", e.getMessage());
        }
        return CartView.of(carts.save(cart));
    }

    @Transactional
    @CachePut(cacheNames = CACHE, key = "#userId")
    public CartView add(Long userId, Long productId, int quantity) {
        var cart = cartFor(userId);
        int current = cart.item(productId).map(CartItem::getQuantity).orElse(0);
        return setQuantity(userId, productId, current + quantity);
    }

    /** Merges a guest (browser) cart into the user's server cart after sign-in; invalid lines are skipped. */
    @Transactional
    @CachePut(cacheNames = CACHE, key = "#userId")
    public CartView merge(Long userId, Map<Long, Integer> guestLines) {
        var cart = cartFor(userId);
        var products = catalog.findProducts(guestLines.keySet());
        var stock = inventory.availableStock(guestLines.keySet());
        guestLines.forEach((productId, qty) -> {
            var p = products.get(productId);
            if (p == null || !p.active() || qty <= 0) return;
            int current = cart.item(productId).map(CartItem::getQuantity).orElse(0);
            int target = Math.min(current + qty, Math.min(Cart.MAX_QTY_PER_LINE, stock.getOrDefault(productId, 0)));
            if (target > 0) cart.setQuantity(productId, target);
        });
        return CartView.of(carts.save(cart));
    }

    @Override
    public List<CartLine> lines(Long userId) {
        return carts.findByUserId(userId).map(c -> c.getItems().stream()
                .map(i -> new CartLine(i.getProductId(), i.getQuantity())).toList()).orElse(List.of());
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CACHE, key = "#userId")
    public void clear(Long userId) {
        carts.findByUserId(userId).ifPresent(Cart::clear);
    }

    private void validate(Long productId, int quantity) {
        ProductSnapshot p = catalog.findProduct(productId).filter(ProductSnapshot::active)
                .orElseThrow(() -> new NotFoundException("Product", productId));
        int available = inventory.availableStock(p.id());
        if (available <= 0) throw new BusinessRuleException("out-of-stock", p.title() + " is out of stock");
        if (quantity > available) {
            throw new BusinessRuleException("insufficient-stock", "Only " + available + " units of " + p.title() + " left");
        }
    }

    private Cart cartFor(Long userId) {
        return carts.findByUserId(userId).orElseGet(() -> {
            try {
                return carts.saveAndFlush(new Cart(userId));
            } catch (DataIntegrityViolationException race) {
                return carts.findByUserId(userId).orElseThrow();
            }
        });
    }
}
