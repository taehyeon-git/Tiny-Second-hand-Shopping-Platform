package com.tinysecondhand.marketplace.storage;

public interface PrivateStorageProvider {
    void put(String key, byte[] bytes, String contentType);
    StorageProvider.StoredObject get(String key);
    void delete(String key);
}
