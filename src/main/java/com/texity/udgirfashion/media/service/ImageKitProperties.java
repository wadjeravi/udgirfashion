package com.texity.udgirfashion.media.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ImageKit account settings. Keys come from environment variables; never commit the private key.
 * @param urlEndpoint e.g. https://ik.imagekit.io/your_id (image URL = urlEndpoint + filePath)
 */
@ConfigurationProperties("imagekit")
public record ImageKitProperties(String publicKey, String privateKey, String urlEndpoint,
                                 String apiBaseUrl, String uploadUrl) {

    public ImageKitProperties {
        if (apiBaseUrl == null || apiBaseUrl.isBlank()) {
            apiBaseUrl = "https://api.imagekit.io/v1";
        }
        if (uploadUrl == null || uploadUrl.isBlank()) {
            uploadUrl = "https://upload.imagekit.io/api/v1/files/upload";
        }
    }

    public boolean configured() {
        return privateKey != null && !privateKey.isBlank() && publicKey != null && !publicKey.isBlank();
    }
}
