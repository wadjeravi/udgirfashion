package com.texity.udgirfashion.catalog.dto;

import com.texity.udgirfashion.catalog.entity.ProductStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull ProductStatus status) {
}
