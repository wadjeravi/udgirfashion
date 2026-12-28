package com.texity.udgirfashion.common.exception;

import org.springframework.http.HttpStatus;

/** Stable error codes (design doc LLD §11). The app translates messages by code, so never rename one. */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Some fields are invalid"),
    INVALID_STATUS_TRANSITION(HttpStatus.BAD_REQUEST, "This status change is not allowed"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Login required"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "You are not allowed to do this"),
    MERCHANT_NOT_ACTIVE(HttpStatus.FORBIDDEN, "Your store is not active yet"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Not found"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
    OUT_OF_STOCK(HttpStatus.CONFLICT, "Not enough stock"),
    STOCK_BELOW_RESERVED(HttpStatus.CONFLICT, "Stock can't be lower than the quantity held for unpaid orders"),
    DUPLICATE_SKU(HttpStatus.CONFLICT, "This SKU is already used in your store"),
    DUPLICATE_VARIANT(HttpStatus.CONFLICT, "A variant with these options already exists"),
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, "Someone else changed this. Reload and try again"),
    PUBLISH_CHECKS_FAILED(HttpStatus.UNPROCESSABLE_CONTENT, "The product is not ready to publish"),
    IMAGE_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Image service is not available"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
