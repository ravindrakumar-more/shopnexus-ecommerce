package com.shopnexus.catalog.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopnexus.catalog.internal.CatalogCommandService;
import com.shopnexus.catalog.internal.CatalogQueryService;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ProductUpsertRequest;
import com.shopnexus.shared.web.PageResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin · Products")
class AdminProductController {

    private final CatalogQueryService queries;
    private final CatalogCommandService commands;
    private final StockEnricher stock;

    AdminProductController(CatalogQueryService queries, CatalogCommandService commands, StockEnricher stock) {
        this.queries = queries;
        this.commands = commands;
        this.stock = stock;
    }

    @GetMapping
    PageResponse<ProductDto> list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return stock.enrich(queries.adminList(q, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProductDto create(@Valid @RequestBody ProductUpsertRequest req) {
        return stock.enrich(commands.create(req));
    }

    @PutMapping("/{id}")
    ProductDto update(@PathVariable Long id, @Valid @RequestBody ProductUpsertRequest req) {
        return stock.enrich(commands.update(id, req));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deactivate(@PathVariable Long id) {
        commands.setActive(id, false);
    }

    @PostMapping("/{id}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void activate(@PathVariable Long id) {
        commands.setActive(id, true);
    }
}
