package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** All variants are saved, or none. */
public record VariantsRequest(@NotEmpty @Size(max = 50) List<@Valid VariantRequest> variants) {
}
