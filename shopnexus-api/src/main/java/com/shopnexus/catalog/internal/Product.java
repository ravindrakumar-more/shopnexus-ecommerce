package com.shopnexus.catalog.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import com.shopnexus.shared.persistence.AuditedEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "products", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(nullable = false)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id", nullable = false)
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal mrp;

    @Column(length = 40)
    private String badge;

    @Column(name = "rating_avg", nullable = false, precision = 2, scale = 1)
    private BigDecimal ratingAvg = BigDecimal.ZERO;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<ProductImage> images = new ArrayList<>();

    @ElementCollection
    @CollectionTable(schema = "catalog", name = "product_highlights", joinColumns = @JoinColumn(name = "product_id"))
    @OrderColumn(name = "position")
    @Column(name = "text", nullable = false)
    private List<String> highlights = new ArrayList<>();

    Product(String sku) {
        this.sku = sku;
    }

    void update(String title, Brand brand, Category category, String description, BigDecimal price, BigDecimal mrp,
            String badge, List<String> imageUrls, List<String> highlights) {
        if (price.compareTo(mrp) > 0) {
            throw new IllegalArgumentException("price must not exceed MRP");
        }
        this.title = title;
        this.brand = brand;
        this.category = category;
        this.description = description;
        this.price = price;
        this.mrp = mrp;
        this.badge = badge;
        this.images.clear();
        for (int i = 0; i < imageUrls.size(); i++) {
            this.images.add(new ProductImage(this, i, imageUrls.get(i)));
        }
        this.highlights.clear();
        this.highlights.addAll(highlights);
    }

    void setActive(boolean active) {
        this.active = active;
    }

    /** Incrementally folds a new rating into the stored average. */
    void addRating(int rating) {
        var total = ratingAvg.multiply(BigDecimal.valueOf(ratingCount)).add(BigDecimal.valueOf(rating));
        ratingCount += 1;
        ratingAvg = total.divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
    }

    String primaryImage() {
        return images.isEmpty() ? null : images.getFirst().getUrl();
    }
}
