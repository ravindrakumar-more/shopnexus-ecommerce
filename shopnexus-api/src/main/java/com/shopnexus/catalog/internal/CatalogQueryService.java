package com.shopnexus.catalog.internal;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.catalog.CatalogApi;
import com.shopnexus.catalog.ProductSnapshot;
import com.shopnexus.catalog.search.ProductQuery;
import com.shopnexus.catalog.search.ProductSearchEngine;
import com.shopnexus.catalog.web.dto.CategoryDto;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ReviewDto;
import com.shopnexus.shared.error.NotFoundException;
import com.shopnexus.shared.web.PageResponse;

/** Read side of the catalog. Results are cached in Redis (see {@link CatalogCaches}); stock is never cached. */
@Service
@Transactional(readOnly = true)
public class CatalogQueryService implements CatalogApi {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ReviewRepository reviews;
    private final ProductSearchEngine searchEngine;

    CatalogQueryService(ProductRepository products, CategoryRepository categories, ReviewRepository reviews,
            ProductSearchEngine searchEngine) {
        this.products = products;
        this.categories = categories;
        this.reviews = reviews;
        this.searchEngine = searchEngine;
    }

    @Cacheable(CatalogCaches.CATEGORIES)
    public List<CategoryDto> categories() {
        return categories.findAllByOrderBySortOrderAsc().stream().map(ProductMapper::toDto).toList();
    }

    @Cacheable(cacheNames = CatalogCaches.PRODUCT, key = "#id")
    public ProductDto product(Long id) {
        return products.findWithDetailsById(id).filter(Product::isActive).map(ProductMapper::toDto)
                .orElseThrow(() -> new NotFoundException("Product", id));
    }

    @Cacheable(cacheNames = CatalogCaches.SEARCH, key = "#query.toString()")
    public PageResponse<ProductDto> search(ProductQuery query) {
        var hits = searchEngine.search(query);
        var byId = products.findByIdIn(hits.productIds()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        // keep the engine's ordering
        var items = hits.productIds().stream().map(byId::get).filter(java.util.Objects::nonNull)
                .map(ProductMapper::toDto).toList();
        return new PageResponse<>(items, hits.total(), query.page(), query.size());
    }

    @Cacheable(cacheNames = CatalogCaches.REVIEWS, key = "#productId + ':' + #page + ':' + #size")
    public PageResponse<ReviewDto> reviews(Long productId, int page, int size) {
        if (!products.existsById(productId)) throw new NotFoundException("Product", productId);
        return PageResponse.of(reviews.findByProductIdOrderByCreatedAtDesc(productId, PageRequest.of(page, Math.min(size, 50))),
                ProductMapper::toDto);
    }

    public PageResponse<ProductDto> adminList(String q, int page, int size) {
        var query = new ProductQuery(q, null, ProductQuery.Sort.RELEVANCE, null, null, null, page, size);
        // admins also see inactive products
        var result = products.findAll(JpaProductSearchEngine.spec(query, false), PageRequest.of(query.page(), query.size()));
        return PageResponse.of(result, ProductMapper::toDto);
    }

    /* ---------------- CatalogApi ---------------- */

    @Override
    public Optional<ProductSnapshot> findProduct(Long productId) {
        return products.findWithDetailsById(productId).map(ProductMapper::toSnapshot);
    }

    @Override
    public Map<Long, ProductSnapshot> findProducts(Collection<Long> productIds) {
        return products.findByIdIn(productIds).stream()
                .sorted(Comparator.comparing(Product::getId))
                .collect(Collectors.toMap(Product::getId, ProductMapper::toSnapshot));
    }

    @Override
    public long countActiveProducts() {
        return products.countByActiveTrue();
    }

    public String searchEngineName() {
        return searchEngine.name();
    }
}
