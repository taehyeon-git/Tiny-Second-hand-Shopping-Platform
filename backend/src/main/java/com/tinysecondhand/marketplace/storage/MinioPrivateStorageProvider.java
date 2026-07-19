package com.tinysecondhand.marketplace.storage;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import java.io.ByteArrayInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "minio")
public class MinioPrivateStorageProvider implements PrivateStorageProvider {
    private final MinioClient client;
    private final String bucket;

    public MinioPrivateStorageProvider(
            @Value("${app.minio.endpoint}") String endpoint,
            @Value("${app.minio.access-key}") String accessKey,
            @Value("${app.minio.secret-key}") String secretKey,
            @Value("${app.minio.private-bucket}") String bucket) {
        this.client = MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
        this.bucket = bucket;
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        try {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(key)
                    .contentType(contentType)
                    .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                    .build());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not persist private object", exception);
        }
    }

    @Override
    public StorageProvider.StoredObject get(String key) {
        try (var input = client.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            return new StorageProvider.StoredObject(
                    input.readAllBytes(), key.endsWith(".png") ? "image/png" : "image/jpeg");
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    @Override
    public void delete(String key) {
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (Exception exception) {
            throw new IllegalStateException("Could not delete private object", exception);
        }
    }
}
