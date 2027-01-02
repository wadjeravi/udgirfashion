package com.texity.udgirfashion.catalog.dto;

import java.math.BigDecimal;

/** One product in the customer feed. */
public record ProductCard(Long id, String title, String brand, BigDecimal price, BigDecimal mrp, boolean inStock,
                          String imageUrl, BigDecimal ratingAvg, int ratingCount) {
}
