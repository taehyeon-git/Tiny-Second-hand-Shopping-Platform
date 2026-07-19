package com.tinysecondhand.marketplace.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.report.repository.ReportAttachmentRepository;
import org.junit.jupiter.api.Test;

class StorageControllerTest {
    private final StorageProvider storage = mock(StorageProvider.class);
    private final ReportAttachmentRepository attachments = mock(ReportAttachmentRepository.class);
    private final StorageController controller = new StorageController(storage, attachments);

    @Test
    void blocksLegacyReportAttachmentFromPublicFileRoute() {
        when(attachments.existsByStorageKey("11111111-1111-1111-1111-111111111111.jpg"))
                .thenReturn(true);

        assertThatThrownBy(() -> controller.file("11111111-1111-1111-1111-111111111111.jpg"))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
    }

    @Test
    void keepsPublicProductImageAvailable() {
        String key = "22222222-2222-2222-2222-222222222222.png";
        when(attachments.existsByStorageKey(key)).thenReturn(false);
        when(storage.get(key)).thenReturn(new StorageProvider.StoredObject(new byte[] {1, 2}, "image/png"));

        var response = controller.file(key);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsExactly(1, 2);
    }
}
