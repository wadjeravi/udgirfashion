package com.texity.udgirfashion.media.service;

import java.util.Optional;

/** The ImageKit calls the backend needs. Tests replace this with a fake. */
public interface ImageKitClient {

    record FileDetails(String fileId, String filePath, long sizeBytes, String mime, Integer width, Integer height) {
    }

    /** Empty if ImageKit has no file with this id. */
    Optional<FileDetails> getFile(String fileId);

    void deleteFile(String fileId);
}
