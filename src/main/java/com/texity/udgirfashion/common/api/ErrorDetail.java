package com.texity.udgirfashion.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

/** One problem inside an error: which field (if any), a stable code the app can translate, and a message. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(String field, String code, String message) {

    public static ErrorDetail of(String field, String code, String message) {
        return new ErrorDetail(field, code, message);
    }
}
