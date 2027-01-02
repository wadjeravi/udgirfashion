package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/**
 * Create and update share this body. version is required on update (it must match what you last read),
 * and ignored on create. Any merchantId sent by the app is ignored: the store comes from the token.
 */
public record ProductRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 5000) String description,
        @Size(max = 100) String brand,
        @NotBlank @Pattern(regexp = "\\d{4}|\\d{6}|\\d{8}", message = "must be 4, 6 or 8 digits") String hsnCode,
        Map<String, Object> attributes,
        @Size(max = 30) List<Map<String, Object>> sizeChart,
        @Size(max = 60) String countryOfOrigin,
        @Size(max = 1000) String manufacturerInfo,
        @Size(max = 10) List<Long> extraCategoryIds,
        Long version) {
}
