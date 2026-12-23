package com.texity.udgirfashion.storage;

import java.util.Set;

/**
 * Where a file goes in ImageKit, and which file types it accepts.
 * Final path: {rootFolder}/{path}/{ownerId}/{unique-file-name}, e.g. /dev/products/12/abc_XyZ.jpg
 */
public enum ImageFolder {

    PRODUCTS("products", Types.IMAGES),
    CATEGORIES("categories", Types.IMAGES),
    BANNERS("banners", Types.IMAGES),
    NOTIFICATIONS("notifications", Types.IMAGES),
    MERCHANT_DOCUMENTS("merchant-documents", Types.IMAGES_AND_PDF);

    private final String path;
    private final Set<String> allowedContentTypes;

    ImageFolder(String path, Set<String> allowedContentTypes) {
        this.path = path;
        this.allowedContentTypes = allowedContentTypes;
    }

    public String path() {
        return path;
    }

    public boolean accepts(String contentType) {
        return contentType != null && allowedContentTypes.contains(contentType.toLowerCase());
    }

    public Set<String> allowedContentTypes() {
        return allowedContentTypes;
    }

    private static final class Types {
        static final Set<String> IMAGES = Set.of("image/jpeg", "image/png", "image/webp");
        static final Set<String> IMAGES_AND_PDF = Set.of("image/jpeg", "image/png", "image/webp", "application/pdf");
    }
}
