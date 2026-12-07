package com.shopnexus.catalog.search;

/** Strategy for storefront search. Implementations: PostgreSQL (default) and Elasticsearch. */
public interface ProductSearchEngine {

    SearchHits search(ProductQuery query);

    String name();
}
