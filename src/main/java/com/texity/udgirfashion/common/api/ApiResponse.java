package com.texity.udgirfashion.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/** The envelope every endpoint returns: {"success": true, "data": ..., "meta": ...} or {"success": false, "error": ...}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, T data, PageMeta meta, ApiError error) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null, null);
    }

    public static <T> ApiResponse<List<T>> page(PageResult<T> page) {
        return new ApiResponse<>(true, page.items(), new PageMeta(page.page(), page.size(), page.total()), null);
    }

    public static ApiResponse<Void> fail(ApiError error) {
        return new ApiResponse<>(false, null, null, error);
    }
}
