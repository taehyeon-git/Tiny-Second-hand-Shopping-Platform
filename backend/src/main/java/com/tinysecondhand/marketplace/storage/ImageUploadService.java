package com.tinysecondhand.marketplace.storage;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageUploadService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png");
    private final StorageProvider storage;

    public ImageUploadService(StorageProvider storage) {
        this.storage = storage;
    }

    public UploadedImage upload(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "image" : file.getOriginalFilename();
        if (file.isEmpty() || file.getSize() > MAX_SIZE) {
            throw new BusinessException(file.getSize() > MAX_SIZE
                    ? ErrorCode.FILE_TOO_LARGE : ErrorCode.UNSUPPORTED_FILE);
        }
        if (original.contains("/") || original.contains("\\") || original.chars().filter(ch -> ch == '.').count() > 1) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!TYPES.contains(contentType)) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
        try {
            byte[] bytes = file.getBytes();
            Signature signature = signature(bytes);
            if (!signature.contentType().equals(contentType)) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            }
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() < 100 || image.getHeight() < 100
                    || image.getWidth() > 10000 || image.getHeight() > 10000) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            }
            String id = UUID.randomUUID().toString();
            String key = id + "." + signature.extension();
            String thumbnailKey = id + "-thumb." + signature.extension();
            byte[] thumbnail = thumbnail(image, signature.extension());
            storage.put(key, bytes, contentType);
            try {
                storage.put(thumbnailKey, thumbnail, contentType);
            } catch (RuntimeException exception) {
                storage.delete(key);
                throw exception;
            }
            return new UploadedImage(
                    key,
                    thumbnailKey,
                    original.replaceAll("[\\r\\n]", "_"),
                    contentType,
                    bytes.length,
                    "/api/files/" + key,
                    "/api/files/" + thumbnailKey);
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
    }

    public void delete(String key, String thumbnailKey) {
        storage.delete(key);
        if (thumbnailKey != null) {
            storage.delete(thumbnailKey);
        }
    }

    private Signature signature(byte[] bytes) {
        if (bytes.length >= 8
                && (bytes[0] & 0xff) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4e
                && bytes[3] == 0x47
                && bytes[4] == 0x0d
                && bytes[5] == 0x0a
                && bytes[6] == 0x1a
                && bytes[7] == 0x0a) {
            return new Signature("image/png", "png");
        }
        if (bytes.length >= 3
                && (bytes[0] & 0xff) == 0xff
                && (bytes[1] & 0xff) == 0xd8
                && (bytes[2] & 0xff) == 0xff) {
            return new Signature("image/jpeg", "jpg");
        }
        throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
    }

    private byte[] thumbnail(BufferedImage source, String format) throws IOException {
        int width = Math.min(480, source.getWidth());
        int height = Math.max(1, (int) Math.round(source.getHeight() * (width / (double) source.getWidth())));
        int type = "jpg".equals(format) ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;
        BufferedImage target = new BufferedImage(width, height, type);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(source, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(target, format, output);
        return output.toByteArray();
    }

    private record Signature(String contentType, String extension) {}

    public record UploadedImage(
            String key,
            String thumbnailKey,
            String originalFilename,
            String contentType,
            long size,
            String imageUrl,
            String thumbnailUrl) {}
}
