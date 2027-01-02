package com.texity.udgirfashion.catalog.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** The customer product page. No stock numbers, only an in-stock flag per variant. */
public record PublicProductView(
        Long id, String title, String description, String brand, Category category,
        Map<String, Object> attributes, List<Map<String, Object>> sizeChart,
        String countryOfOrigin, String manufacturerInfo,
        BigDecimal price, BigDecimal mrp, boolean inStock,
        BigDecimal ratingAvg, int ratingCount,
        Seller seller, ReturnPolicy returnPolicy,
        List<Variant> variants, List<Image> images) {

    public record Category(Long id, String name) {
    }

    public record Seller(Long id, String storeName) {
    }

    public record ReturnPolicy(boolean returnable, int windowDays) {
    }

    public record Variant(Long id, Map<String, String> options, BigDecimal mrp, BigDecimal sellingPrice,
                          boolean inStock, String netQuantity) {
    }

    public record Image(String url, Map<String, String> optionFilter, String altText) {
    }
}
