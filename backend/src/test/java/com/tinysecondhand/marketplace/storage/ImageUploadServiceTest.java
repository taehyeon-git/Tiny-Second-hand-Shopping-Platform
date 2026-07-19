package com.tinysecondhand.marketplace.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ImageUploadServiceTest {
    @Test
    void storesValidatedPngAndThumbnailWithGeneratedKeys() throws Exception {
        StorageProvider storage = mock(StorageProvider.class);
        PrivateStorageProvider privateStorage = mock(PrivateStorageProvider.class);
        ImageUploadService service = new ImageUploadService(storage, privateStorage);

        ImageUploadService.UploadedImage result = service.upload(file("photo.png", "image/png", png(120, 120)));

        assertThat(result.key()).endsWith(".png").doesNotContain("photo");
        assertThat(result.thumbnailKey()).endsWith("-thumb.png");
        verify(storage).put(org.mockito.ArgumentMatchers.eq(result.key()), any(byte[].class),
                org.mockito.ArgumentMatchers.eq("image/png"));
        verify(storage).put(org.mockito.ArgumentMatchers.eq(result.thumbnailKey()), any(byte[].class),
                org.mockito.ArgumentMatchers.eq("image/png"));
    }

    @Test
    void rejectsDoubleExtensionMimeSpoofSvgAndOversizedDimensions() throws Exception {
        StorageProvider storage = mock(StorageProvider.class);
        ImageUploadService service = new ImageUploadService(storage, mock(PrivateStorageProvider.class));
        byte[] valid = png(120, 120);

        assertUnsupported(() -> service.upload(file("photo.exe.png", "image/png", valid)));
        assertUnsupported(() -> service.upload(file("photo.png", "image/jpeg", valid)));
        assertUnsupported(() -> service.upload(file("image.svg", "image/svg+xml", "<svg/>".getBytes())));
        assertUnsupported(() -> service.upload(file("wide.png", "image/png", png(8001, 100))));
        verify(storage, never()).put(any(), any(), any());
    }

    @Test
    void removesOriginalWhenThumbnailStorageFails() throws Exception {
        StorageProvider storage = mock(StorageProvider.class);
        ImageUploadService service = new ImageUploadService(storage, mock(PrivateStorageProvider.class));
        doThrow(new IllegalStateException("thumbnail write failed"))
                .when(storage).put(contains("-thumb."), any(byte[].class), any());

        assertThatThrownBy(() -> service.upload(file("photo.png", "image/png", png(120, 120))))
                .isInstanceOf(IllegalStateException.class);
        verify(storage).delete(org.mockito.ArgumentMatchers.matches("^[a-f0-9-]+\\.png$"));
    }

    private void assertUnsupported(org.assertj.core.api.ThrowableAssert.ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.UNSUPPORTED_FILE);
    }

    private MockMultipartFile file(String name, String type, byte[] bytes) {
        return new MockMultipartFile("file", name, type, bytes);
    }

    private byte[] png(int width, int height) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
