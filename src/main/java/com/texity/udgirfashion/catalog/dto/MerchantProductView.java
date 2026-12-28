package com.texity.udgirfashion.catalog.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** What a merchant (or admin) sees: everything, including stock and the version for the next update. */
public record MerchantProductView(
        Long id, Long merchantId, String status, boolean blocked, String blockedReason,
        Long categoryId, List<Long> extraCategoryIds,
        String title, String slug, String description, String brand, String hsnCode,
        Map<String, Object> attributes, List<Map<String, Object>> sizeChart,
        String countryOfOrigin, String manufacturerInfo,
        BigDecimal listPrice, BigDecimal listMrp, boolean inStock, String primaryImageUrl,
        Long version, Instant createdAt, Instant updatedAt,
        List<Variant> variants, List<Image> images) {

    public record Variant(Long id, String sku, Map<String, String> options, BigDecimal mrp, BigDecimal sellingPrice,
                          int stockQty, int reservedQty, int availableQty, int weightGrams,
                          String netQuantity, String barcode, boolean active, Long version) {
    }

    public record Image(Long id, String url, String filePath, Map<String, String> optionFilter, String altText,
                        Integer width, Integer height, int sortOrder) {
    }
}
