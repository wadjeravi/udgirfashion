package com.texity.udgirfashion.media.service;

import java.util.Set;

/** Upload limits (design doc §10). */
public final class ImageRules {

    public static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    public static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    public static final int MAX_IMAGES_PER_PRODUCT = 10;

    private ImageRules() {
    }

    /** Every product image of a merchant must be uploaded into this folder. */
    public static String productFolder(long merchantId) {
        return "/products/" + merchantId;
    }
}
