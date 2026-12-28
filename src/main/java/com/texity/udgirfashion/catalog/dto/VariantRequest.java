package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Map;

public record VariantRequest(
        @NotBlank @Size(max = 60) @Pattern(regexp = "[A-Za-z0-9._/-]+", message = "letters, digits and . _ / - only") String sku,
        @NotNull Map<String, String> options,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal mrp,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal sellingPrice,
        @NotNull @PositiveOrZero @Max(1_000_000) Integer stockQty,
        @NotNull @Positive @Max(100_000) Integer weightGrams,
        @Size(max = 40) String netQuantity,
        @Size(max = 40) String barcode) {
}
