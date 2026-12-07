package com.shopnexus.catalog.internal;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.catalog.ProductChanged;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ProductUpsertRequest;
import com.shopnexus.catalog.web.dto.ReviewDto;
import com.shopnexus.catalog.web.dto.ReviewRequest;
import com.shopnexus.inventory.InventoryApi;
import com.shopnexus.shared.error.BusinessRuleException;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.security.AuthenticatedUser;

/** Write side of the catalog; every write evicts the affected cache entries. */
@Service
@Transactional
public class CatalogCommandService {

    private final ProductRepository products;
    private final BrandRepository brands;
    private final CategoryRepository categories;
    private final ReviewRepository reviews;
    private final InventoryApi inventory;
    private final ApplicationEventPublisher events;

    CatalogCommandService(ProductRepository products, BrandRepository brands, CategoryRepository categories,
            ReviewRepository reviews, InventoryApi inventory, ApplicationEventPublisher events) {
        this.products = products;
        this.brands = brands;
        this.categories = categories;
        this.reviews = reviews;
        this.inventory = inventory;
        this.events = events;
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CatalogCaches.REVIEWS, allEntries = true),
            @CacheEvict(cacheNames = CatalogCaches.PRODUCT, key = "#productId"),
            @CacheEvict(cacheNames = CatalogCaches.SEARCH, allEntries = true) })
    public ReviewDto addReview(Long productId, AuthenticatedUser user, ReviewRequest req) {
        var product = products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("Product", productId));
        if (reviews.existsByProductIdAndUserId(productId, user.id())) {
            throw new BusinessRuleException("already-reviewed", "You have already reviewed this product");
        }
        var review = reviews.save(new Review(product, user.id(), user.name(), req.rating(),
                req.title() == null || req.title().isBlank() ? null : req.title().trim(), req.comment().trim()));
        product.addRating(req.rating());
        events.publishEvent(new ProductChanged(productId));
        return ProductMapper.toDto(review);
    }

    @CacheEvict(cacheNames = CatalogCaches.SEARCH, allEntries = true)
    public ProductDto create(ProductUpsertRequest req) {
        if (products.existsBySku(req.sku())) {
            throw new BusinessRuleException("duplicate-sku", "A product with SKU " + req.sku() + " already exists");
        }
        var product = new Product(req.sku());
        apply(product, req);
        product = products.saveAndFlush(product);
        inventory.setOnHand(product.getId(), req.initialStock() == null ? 0 : req.initialStock());
        events.publishEvent(new ProductChanged(product.getId()));
        return ProductMapper.toDto(product);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CatalogCaches.PRODUCT, key = "#id"),
            @CacheEvict(cacheNames = CatalogCaches.SEARCH, allEntries = true) })
    public ProductDto update(Long id, ProductUpsertRequest req) {
        var product = products.findWithDetailsById(id).orElseThrow(() -> new NotFoundException("Product", id));
        if (!product.getSku().equals(req.sku())) {
            throw new BusinessRuleException("sku-immutable", "SKU cannot be changed");
        }
        apply(product, req);
        events.publishEvent(new ProductChanged(id));
        return ProductMapper.toDto(product);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CatalogCaches.PRODUCT, key = "#id"),
            @CacheEvict(cacheNames = CatalogCaches.SEARCH, allEntries = true) })
    public void setActive(Long id, boolean active) {
        var product = products.findById(id).orElseThrow(() -> new NotFoundException("Product", id));
        product.setActive(active);
        events.publishEvent(new ProductChanged(id));
    }

    private void apply(Product product, ProductUpsertRequest req) {
        var category = categories.findBySlug(req.category().toLowerCase())
                .orElseThrow(() -> new BusinessRuleException("unknown-category", "Unknown category " + req.category()));
        var brand = brands.findByNameIgnoreCase(req.brand().trim()).orElseGet(() -> brands.save(new Brand(req.brand().trim())));
        try {
            product.update(req.title().trim(), brand, category, req.description().trim(), req.price(), req.mrp(),
                    req.badge(), req.images(), req.highlights() == null ? java.util.List.of() : req.highlights());
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("invalid-product", e.getMessage());
        }
    }
}
