package com.texity.udgirfashion.catalog.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** Every image id of the product, in the new order. The first becomes the main image. */
public record ImageOrderRequest(@NotEmpty List<Long> imageIds) {
}
