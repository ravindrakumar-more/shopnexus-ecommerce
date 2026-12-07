package com.shopnexus.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductRatingTest {

    @Test
    void foldsNewRatingIntoAverage() {
        var p = new Product("SKU-1");
        p.addRating(5);
        p.addRating(4);
        assertThat(p.getRatingAvg()).isEqualByComparingTo("4.5");
        assertThat(p.getRatingCount()).isEqualTo(2);
    }
}
