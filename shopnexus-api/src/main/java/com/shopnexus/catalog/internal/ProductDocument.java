package com.shopnexus.catalog.internal;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

/** Denormalised search projection of a product. PostgreSQL stays the source of truth. */
@Document(indexName = "shopnexus-products", createIndex = false)
@Setting(shards = 1, replicas = 0)
record ProductDocument(
        @Id Long id,
        @Field(type = FieldType.Text, analyzer = "english") String title,
        @Field(type = FieldType.Text) String brand,
        @Field(type = FieldType.Keyword) String category,
        @Field(type = FieldType.Text) String categoryName,
        @Field(type = FieldType.Double) double price,
        @Field(type = FieldType.Double) double rating,
        @Field(type = FieldType.Integer) int ratingCount,
        @Field(type = FieldType.Double) double discount,
        @Field(type = FieldType.Long) long createdAt,
        @Field(type = FieldType.Boolean) boolean active) {

    static ProductDocument from(Product p) {
        double mrp = p.getMrp().doubleValue();
        return new ProductDocument(p.getId(), p.getTitle(), p.getBrand().getName(), p.getCategory().getSlug(),
                p.getCategory().getName(), p.getPrice().doubleValue(), p.getRatingAvg().doubleValue(),
                p.getRatingCount(), mrp == 0 ? 0 : (mrp - p.getPrice().doubleValue()) / mrp,
                p.getCreatedAt() == null ? 0 : p.getCreatedAt().toEpochMilli(), p.isActive());
    }
}
