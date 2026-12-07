package com.shopnexus.catalog.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 150) String title,
        @NotBlank @Size(min = 3, max = 4000) String comment) {
}
