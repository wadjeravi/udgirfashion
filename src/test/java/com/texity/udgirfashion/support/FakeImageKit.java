package com.texity.udgirfashion.support;

import com.texity.udgirfashion.media.service.ImageKitClient;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stands in for ImageKit: tests "upload" a file by putting its details here. */
public class FakeImageKit implements ImageKitClient {

    private final Map<String, FileDetails> files = new ConcurrentHashMap<>();
    public final List<String> deleted = new CopyOnWriteArrayList<>();

    public void upload(String fileId, String filePath, long sizeBytes, String mime) {
        files.put(fileId, new FileDetails(fileId, filePath, sizeBytes, mime, 800, 1000));
    }

    public void clear() {
        files.clear();
        deleted.clear();
    }

    @Override
    public Optional<FileDetails> getFile(String fileId) {
        return Optional.ofNullable(files.get(fileId));
    }

    @Override
    public void deleteFile(String fileId) {
        deleted.add(fileId);
        files.remove(fileId);
    }
}
