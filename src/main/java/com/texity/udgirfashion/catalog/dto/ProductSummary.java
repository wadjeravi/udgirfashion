package com.texity.udgirfashion.catalog.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** One row in the merchant and admin product lists. */
public record ProductSummary(Long id, Long merchantId, String title, String status, boolean blocked, Long categoryId,
                             BigDecimal listPrice, BigDecimal listMrp, boolean inStock, String primaryImageUrl,
                             int variantCount, int totalStock, Instant updatedAt) {
}
