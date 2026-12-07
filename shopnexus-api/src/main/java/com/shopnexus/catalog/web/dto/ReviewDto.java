package com.shopnexus.catalog.web.dto;

import java.time.Instant;

public record ReviewDto(String id, String productId, String userName, int rating, String title, String comment,
        Instant date, boolean verified) {
}
