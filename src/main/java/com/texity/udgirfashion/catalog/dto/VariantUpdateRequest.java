package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Only the fields you send change. version must match the variant you last read. */
public record VariantUpdateRequest(
        @NotNull Long version,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal mrp,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal sellingPrice,
        @PositiveOrZero @Max(1_000_000) Integer stockQty,
        @Positive @Max(100_000) Integer weightGrams,
        @Size(max = 40) String netQuantity,
        @Size(max = 40) String barcode,
        Boolean active) {
}
