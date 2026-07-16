package com.tinysecondhand.marketplace.storage;

public interface StorageProvider {
    void put(String key, byte[] bytes, String contentType);
    StoredObject get(String key);
    void delete(String key);

    record StoredObject(byte[] bytes, String contentType) {}
}
