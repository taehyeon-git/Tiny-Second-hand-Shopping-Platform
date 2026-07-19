package com.tinysecondhand.marketplace.storage;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.report.repository.ReportAttachmentRepository;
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
    private final ReportAttachmentRepository reportAttachments;

    public StorageController(StorageProvider storage, ReportAttachmentRepository reportAttachments) {
        this.storage = storage;
        this.reportAttachments = reportAttachments;
    }

    @GetMapping("/{key:.+}")
    public ResponseEntity<byte[]> file(@PathVariable String key) {
        if (reportAttachments.existsByStorageKey(key)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        StorageProvider.StoredObject object = storage.get(key);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofDays(30)).cachePublic())
                .contentType(MediaType.parseMediaType(object.contentType()))
                .body(object.bytes());
    }
}
