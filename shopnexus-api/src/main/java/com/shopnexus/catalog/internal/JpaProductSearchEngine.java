package com.shopnexus.catalog.internal;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.catalog.search.ProductQuery;
import com.shopnexus.catalog.search.ProductSearchEngine;
import com.shopnexus.catalog.search.SearchHits;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;

/** Search with JPA Criteria on PostgreSQL — zero extra infrastructure. */
@Component
@ConditionalOnProperty(name = "shopnexus.search.engine", havingValue = "postgres", matchIfMissing = true)
class JpaProductSearchEngine implements ProductSearchEngine {

    private final ProductRepository products;

    JpaProductSearchEngine(ProductRepository products) {
        this.products = products;
    }

    @Override
    public String name() {
        return "postgres";
    }

    @Override
    @Transactional(readOnly = true)
    public SearchHits search(ProductQuery q) {
        var page = products.findAll(spec(q, true), PageRequest.of(q.page(), q.size()));
        return new SearchHits(page.getContent().stream().map(Product::getId).toList(), page.getTotalElements());
    }

    static Specification<Product> spec(ProductQuery q, boolean activeOnly) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (activeOnly) where.add(cb.isTrue(root.get("active")));
            var brand = root.join("brand", JoinType.INNER);
            var category = root.join("category", JoinType.INNER);
            if (q.category() != null) where.add(cb.equal(category.get("slug"), q.category()));
            if (q.q() != null) {
                var like = "%" + q.q().replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(brand.get("name")), like),
                        cb.like(cb.lower(category.get("name")), like)));
            }
            if (q.minPrice() != null) where.add(cb.greaterThanOrEqualTo(root.get("price"), q.minPrice()));
            if (q.maxPrice() != null) where.add(cb.lessThanOrEqualTo(root.get("price"), q.maxPrice()));
            if (q.minRating() != null) where.add(cb.greaterThanOrEqualTo(root.get("ratingAvg"), q.minRating()));

            // ordering only applies to the data query, not the count query
            if (!Long.class.equals(query.getResultType()) && !long.class.equals(query.getResultType())) {
                List<Order> order = new ArrayList<>();
                switch (q.sort()) {
                    case PRICE_ASC -> order.add(cb.asc(root.get("price")));
                    case PRICE_DESC -> order.add(cb.desc(root.get("price")));
                    case RATING -> order.add(cb.desc(root.get("ratingAvg")));
                    case NEWEST -> order.add(cb.desc(root.get("createdAt")));
                    case DISCOUNT -> {
                        Expression<Number> discount = cb.quot(cb.diff(root.get("mrp"), root.get("price")), root.get("mrp"));
                        order.add(cb.desc(discount));
                    }
                    case RELEVANCE -> { }
                }
                order.add(cb.asc(root.get("id")));
                query.orderBy(order);
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
