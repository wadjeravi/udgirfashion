package com.texity.udgirfashion.inventory.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

public record BulkStockResult(int total, int updated, int failed, List<Row> rows) {

    /** row = position in the request (or CSV line number); status UPDATED, UNCHANGED or FAILED. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Row(int row, String sku, String status, String code, String message) {
    }
}
