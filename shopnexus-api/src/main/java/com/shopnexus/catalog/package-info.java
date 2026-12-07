/**
 * Product catalog: categories, brands, products (images, highlights) and reviews. Owns the {@code catalog}
 * schema. Reads are cached in Redis; search runs on PostgreSQL or Elasticsearch ({@code shopnexus.search.engine}).
 */
@ApplicationModule(displayName = "Product Catalog")
package com.shopnexus.catalog;

import org.springframework.modulith.ApplicationModule;
