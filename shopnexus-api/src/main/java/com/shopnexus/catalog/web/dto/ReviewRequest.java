package com.shopnexus.catalog.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewRequest(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 150) String title,
        @NotBlank @Size(min = 3, max = 4000) String comment) {
}
