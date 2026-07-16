package com.tinysecondhand.marketplace.storage;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageProvider implements StorageProvider {
    private final Path root;

    public LocalStorageProvider(@Value("${app.storage.local-root}") String root) throws IOException {
        this.root = Path.of(root).toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        Path target = safe(key);
        try {
            Files.write(target, bytes);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not persist upload", exception);
        }
    }

    @Override
    public StoredObject get(String key) {
        Path target = safe(key);
        if (!Files.isRegularFile(target)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        try {
            String contentType = Files.probeContentType(target);
            return new StoredObject(Files.readAllBytes(target), contentType == null ? "application/octet-stream" : contentType);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read upload", exception);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(safe(key));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not delete upload", exception);
        }
    }

    private Path safe(String key) {
        if (!key.matches("[a-f0-9-]{36}(?:-thumb)?\\.(?:jpg|png)")) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return target;
    }
}
