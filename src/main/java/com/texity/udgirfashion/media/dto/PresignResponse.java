package com.texity.udgirfashion.media.dto;

/**
 * What the app needs for ImageKit's client-side upload: POST the file to uploadUrl with publicKey, token,
 * expire, signature and folder. Then send the returned fileId to the "add image" API.
 */
public record PresignResponse(String uploadUrl, String publicKey, String token, long expire, String signature,
                              String folder, long maxSizeBytes) {
}
