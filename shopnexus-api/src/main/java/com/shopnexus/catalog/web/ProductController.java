package com.shopnexus.catalog.web;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.catalog.internal.CatalogCommandService;
import com.shopnexus.catalog.internal.CatalogQueryService;
import com.shopnexus.catalog.search.ProductQuery;
import com.shopnexus.catalog.web.dto.CategoryDto;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ReviewDto;
import com.shopnexus.catalog.web.dto.ReviewRequest;
import com.shopnexus.shared.security.AuthenticatedUser;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Catalog", description = "Public storefront catalog")
class ProductController {

    private final CatalogQueryService queries;
    private final CatalogCommandService commands;
    private final StockEnricher stock;

    ProductController(CatalogQueryService queries, CatalogCommandService commands, StockEnricher stock) {
        this.queries = queries;
        this.commands = commands;
        this.stock = stock;
    }

    @GetMapping("/api/categories")
    ResponseEntity<List<CategoryDto>> categories() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(java.time.Duration.ofMinutes(10)).cachePublic())
                .body(queries.categories());
    }

    @GetMapping("/api/products")
    @Operation(summary = "Search / browse products", description = "sort: relevance | price-asc | price-desc | rating | discount | newest")
    PageResponse<ProductDto> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) String category, @RequestParam(required = false) String sort,
            @RequestParam(required = false) BigDecimal minPrice, @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) BigDecimal minRating, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        var query = new ProductQuery(q, category, ProductQuery.Sort.parse(sort), minPrice, maxPrice, minRating, page, size);
        return stock.enrich(queries.search(query));
    }

    @GetMapping("/api/products/{id}")
    ProductDto product(@PathVariable Long id) {
        return stock.enrich(queries.product(id));
    }

    @GetMapping("/api/products/{id}/reviews")
    PageResponse<ReviewDto> reviews(@PathVariable Long id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return queries.reviews(id, page, size);
    }

    @PostMapping("/api/products/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    ReviewDto addReview(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody ReviewRequest req) {
        return commands.addReview(id, user, req);
    }
}
