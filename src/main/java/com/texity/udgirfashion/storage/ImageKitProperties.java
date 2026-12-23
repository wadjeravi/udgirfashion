package com.texity.udgirfashion.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ImageKit settings, bound from the "imagekit" section of the YAML config.
 *
 * @param urlEndpoint e.g. https://ik.imagekit.io/your_id
 * @param publicKey   public API key (safe to share with clients)
 * @param privateKey  private API key (server only, never commit it)
 * @param rootFolder  top-level folder per environment, e.g. "/dev" locally, "/prod" or "" in production
 */
@ConfigurationProperties(prefix = "imagekit")
public record ImageKitProperties(String urlEndpoint, String publicKey, String privateKey, String rootFolder) {

    public ImageKitProperties {
        urlEndpoint = stripTrailingSlash(urlEndpoint);
        rootFolder = stripTrailingSlash(rootFolder);
    }

    public boolean isConfigured() {
        return notBlank(urlEndpoint) && notBlank(privateKey);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String stripTrailingSlash(String s) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
