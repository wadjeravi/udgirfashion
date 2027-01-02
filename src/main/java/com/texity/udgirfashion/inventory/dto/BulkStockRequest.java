package com.texity.udgirfashion.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Up to 500 rows. Each row is applied on its own: one bad row doesn't stop the others. */
public record BulkStockRequest(@NotEmpty @Size(max = 500) List<@Valid Item> items) {

    public record Item(@NotBlank @Size(max = 60) String sku,
                       @NotNull @PositiveOrZero @Max(1_000_000) Integer stockQty,
                       @Positive @Digits(integer = 8, fraction = 2) BigDecimal sellingPrice) {
    }
}
