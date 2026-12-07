package com.shopnexus.catalog.web.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProductUpsertRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "^[A-Z0-9-]+$", message = "uppercase letters, digits and dashes") String sku,
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 100) String brand,
        @NotBlank String category,
        @NotBlank @Size(max = 10_000) String description,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal mrp,
        @Size(max = 40) String badge,
        @NotEmpty @Size(max = 10) List<@NotBlank @Size(max = 1024) String> images,
        @Size(max = 10) List<@NotBlank @Size(max = 255) String> highlights,
        @Min(0) Integer initialStock) {
}
