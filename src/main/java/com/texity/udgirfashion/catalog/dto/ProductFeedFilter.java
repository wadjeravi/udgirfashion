package com.texity.udgirfashion.catalog.dto;

import java.math.BigDecimal;

/** sort: NEWEST (default), PRICE_ASC, PRICE_DESC, POPULAR, RATING. */
public record ProductFeedFilter(Long categoryId, String q, String brand, BigDecimal minPrice, BigDecimal maxPrice,
                                Boolean inStock, String sort, int page, int size) {
}
