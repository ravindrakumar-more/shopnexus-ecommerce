package com.shopnexus.catalog.search;

import java.util.List;

/** Ordered product ids for one page of results plus the total hit count. */
public record SearchHits(List<Long> productIds, long total) {
}
