package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BlockRequest(@NotBlank @Size(max = 300) String reason) {
}
