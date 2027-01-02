package com.texity.udgirfashion.media.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PresignRequest(@NotNull UploadPurpose purpose, @NotBlank String contentType, @NotNull @Positive Long sizeBytes) {

    public enum UploadPurpose {
        PRODUCT_IMAGE, MERCHANT_DOC, RETURN_IMAGE, REVIEW_IMAGE, DELIVERY_PROOF
    }
}
