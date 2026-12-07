package com.shopnexus.catalog.internal;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.shopnexus.catalog.ProductChanged;
import com.shopnexus.catalog.search.ProductQuery;
import com.shopnexus.catalog.search.ProductSearchEngine;
import com.shopnexus.catalog.search.SearchHits;

import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TextQueryType;

/**
 * Full-text search (fuzzy, boosted fields) on Elasticsearch. Enabled with {@code shopnexus.search.engine=elasticsearch}.
 * The index is rebuilt from PostgreSQL at start-up and kept in sync through {@link ProductChanged} events
 * (delivered via the Modulith outbox, so a temporarily unavailable cluster catches up on retry).
 */
@Component
@ConditionalOnProperty(name = "shopnexus.search.engine", havingValue = "elasticsearch")
class ElasticsearchProductSearchEngine implements ProductSearchEngine {

    private static final Logger log = LoggerFactory.getLogger(ElasticsearchProductSearchEngine.class);

    private final ElasticsearchOperations es;
    private final ProductRepository products;

    ElasticsearchProductSearchEngine(ElasticsearchOperations es, ProductRepository products) {
        this.es = es;
        this.products = products;
    }

    @Override
    public String name() {
        return "elasticsearch";
    }

    @Override
    public SearchHits search(ProductQuery q) {
        List<Query> filters = new ArrayList<>();
        filters.add(Query.of(f -> f.term(t -> t.field("active").value(true))));
        if (q.category() != null) filters.add(Query.of(f -> f.term(t -> t.field("category").value(q.category()))));
        if (q.minPrice() != null || q.maxPrice() != null) {
            filters.add(Query.of(f -> f.range(r -> r.number(n -> {
                n.field("price");
                if (q.minPrice() != null) n.gte(q.minPrice().doubleValue());
                if (q.maxPrice() != null) n.lte(q.maxPrice().doubleValue());
                return n;
            }))));
        }
        if (q.minRating() != null) {
            filters.add(Query.of(f -> f.range(r -> r.number(n -> n.field("rating").gte(q.minRating().doubleValue())))));
        }
        Query must = q.q() == null
                ? Query.of(m -> m.matchAll(a -> a))
                : Query.of(m -> m.multiMatch(mm -> mm.query(q.q()).type(TextQueryType.BestFields).fuzziness("AUTO")
                        .fields("title^3", "brand^2", "categoryName")));

        var query = NativeQuery.builder()
                .withQuery(Query.of(b -> b.bool(bool -> bool.must(must).filter(filters))))
                .withSort(sort(q))
                .withPageable(PageRequest.of(q.page(), q.size()))
                .withTrackTotalHits(true)
                .build();
        var hits = es.search(query, ProductDocument.class);
        return new SearchHits(hits.getSearchHits().stream().map(h -> h.getContent().id()).toList(), hits.getTotalHits());
    }

    private static List<SortOptions> sort(ProductQuery q) {
        List<SortOptions> sorts = new ArrayList<>();
        switch (q.sort()) {
            case PRICE_ASC -> sorts.add(field("price", SortOrder.Asc));
            case PRICE_DESC -> sorts.add(field("price", SortOrder.Desc));
            case RATING -> sorts.add(field("rating", SortOrder.Desc));
            case DISCOUNT -> sorts.add(field("discount", SortOrder.Desc));
            case NEWEST -> sorts.add(field("createdAt", SortOrder.Desc));
            case RELEVANCE -> {
                if (q.q() != null) sorts.add(SortOptions.of(s -> s.score(sc -> sc.order(SortOrder.Desc))));
            }
        }
        sorts.add(field("id", SortOrder.Asc));
        return sorts;
    }

    private static SortOptions field(String name, SortOrder order) {
        return SortOptions.of(s -> s.field(f -> f.field(name).order(order)));
    }

    /* ---------------- index maintenance ---------------- */

    @EventListener(ApplicationReadyEvent.class)
    @Transactional(readOnly = true)
    public void reindexAll() {
        try {
            var index = es.indexOps(ProductDocument.class);
            if (index.exists()) index.delete();
            index.createWithMapping();
            var docs = products.findAll().stream().map(ProductDocument::from).toList();
            es.save(docs);
            index.refresh();
            log.info("Indexed {} products into Elasticsearch", docs.size());
        } catch (RuntimeException e) {
            log.error("Elasticsearch re-index failed — search will fail until the cluster is reachable", e);
        }
    }

    @ApplicationModuleListener
    void on(ProductChanged event) {
        products.findWithDetailsById(event.productId()).map(ProductDocument::from).ifPresent(es::save);
    }
}
