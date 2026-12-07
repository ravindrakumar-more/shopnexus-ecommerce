package com.shopnexus.catalog.internal;

import com.shopnexus.catalog.ProductSnapshot;
import com.shopnexus.catalog.web.dto.CategoryDto;
import com.shopnexus.catalog.web.dto.ProductDto;
import com.shopnexus.catalog.web.dto.ReviewDto;

final class ProductMapper {

    private ProductMapper() {
    }

    static ProductDto toDto(Product p) {
        return new ProductDto(String.valueOf(p.getId()), p.getSku(), p.getTitle(), p.getBrand().getName(),
                p.getCategory().getSlug(), p.getCategory().getName(), p.getPrice(), p.getMrp(), p.getRatingAvg(),
                p.getRatingCount(), 0, p.getImages().stream().map(ProductImage::getUrl).toList(), p.getDescription(),
                java.util.List.copyOf(p.getHighlights()), p.getBadge(), p.isActive());
    }

    static ProductSnapshot toSnapshot(Product p) {
        return new ProductSnapshot(p.getId(), p.getSku(), p.getTitle(), p.primaryImage(), p.getPrice(), p.getMrp(),
                p.isActive());
    }

    static CategoryDto toDto(Category c) {
        return new CategoryDto(c.getSlug(), c.getName(), c.getImageUrl());
    }

    static ReviewDto toDto(Review r) {
        return new ReviewDto(String.valueOf(r.getId()), String.valueOf(r.getProduct().getId()), r.getAuthorName(),
                r.getRating(), r.getTitle(), r.getComment(), r.getCreatedAt(), r.isVerifiedPurchase());
    }
}
