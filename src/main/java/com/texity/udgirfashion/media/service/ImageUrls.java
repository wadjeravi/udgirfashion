package com.texity.udgirfashion.media.service;

import org.springframework.stereotype.Component;

@Component
public class ImageUrls {

    private final ImageKitProperties props;

    public ImageUrls(ImageKitProperties props) {
        this.props = props;
    }

    /** Full URL for a stored path. Sizes are added by the app, e.g. endpoint/tr:w-300/products/12/a.jpg. */
    public String url(String filePath) {
        if (filePath == null) {
            return null;
        }
        String endpoint = props.urlEndpoint();
        if (endpoint == null || endpoint.isBlank()) {
            return filePath;
        }
        return endpoint.replaceAll("/+$", "") + filePath;
    }
}
