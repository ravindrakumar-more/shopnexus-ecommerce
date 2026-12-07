package com.shopnexus.catalog.internal;

import java.time.Duration;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.shopnexus.catalog.web.dto.CategoryDto;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ReviewDto;
import com.shopnexus.shared.cache.CacheSpec;
import com.shopnexus.shared.web.PageResponse;

import tools.jackson.core.type.TypeReference;

@Configuration(proxyBeanMethods = false)
class CatalogCaches {

    static final String CATEGORIES = "catalog.categories";
    static final String PRODUCT = "catalog.product";
    static final String SEARCH = "catalog.search";
    static final String REVIEWS = "catalog.reviews";

    @Bean
    CacheSpec categoriesCache() {
        return CacheSpec.of(CATEGORIES, Duration.ofHours(6), new TypeReference<List<CategoryDto>>() { });
    }

    @Bean
    CacheSpec productCache() {
        return CacheSpec.of(PRODUCT, Duration.ofMinutes(30), new TypeReference<ProductDto>() { });
    }

    @Bean
    CacheSpec searchCache() {
        return CacheSpec.of(SEARCH, Duration.ofMinutes(5), new TypeReference<PageResponse<ProductDto>>() { });
    }

    @Bean
    CacheSpec reviewsCache() {
        return CacheSpec.of(REVIEWS, Duration.ofMinutes(10), new TypeReference<PageResponse<ReviewDto>>() { });
    }
}
