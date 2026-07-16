package com.tinysecondhand.marketplace.storage;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/files")
public class StorageController {
    private final StorageProvider storage;

    public StorageController(StorageProvider storage) {
        this.storage = storage;
    }

    @GetMapping("/{key:.+}")
    public ResponseEntity<byte[]> file(@PathVariable String key) {
        StorageProvider.StoredObject object = storage.get(key);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofDays(30)).cachePublic())
                .contentType(MediaType.parseMediaType(object.contentType()))
                .body(object.bytes());
    }
}
