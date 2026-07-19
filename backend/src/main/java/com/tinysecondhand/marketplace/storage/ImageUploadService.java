package com.tinysecondhand.marketplace.storage;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ImageUploadService {
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final int MAX_DIMENSION = 8000;
    private static final long MAX_PIXELS = 25_000_000L;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png");
    private final StorageProvider storage;
    private final PrivateStorageProvider privateStorage;

    public ImageUploadService(StorageProvider storage, PrivateStorageProvider privateStorage) {
        this.storage = storage;
        this.privateStorage = privateStorage;
    }

    public UploadedImage upload(MultipartFile file) {
        ValidatedImage valid = validate(file);
        String id = UUID.randomUUID().toString();
        String key = id + "." + valid.signature().extension();
        String thumbnailKey = id + "-thumb." + valid.signature().extension();
        try {
            byte[] thumbnail = thumbnail(valid.image(), valid.signature().extension());
            storage.put(key, valid.bytes(), valid.contentType());
            try {
                storage.put(thumbnailKey, thumbnail, valid.contentType());
            } catch (RuntimeException exception) {
                storage.delete(key);
                throw exception;
            }
            return new UploadedImage(
                    key,
                    thumbnailKey,
                    valid.originalFilename(),
                    valid.contentType(),
                    valid.bytes().length,
                    "/api/files/" + key,
                    "/api/files/" + thumbnailKey);
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
    }

    public UploadedImage uploadPrivate(MultipartFile file) {
        ValidatedImage valid = validate(file);
        String key = UUID.randomUUID() + "." + valid.signature().extension();
        privateStorage.put(key, valid.bytes(), valid.contentType());
        return new UploadedImage(
                key,
                null,
                valid.originalFilename(),
                valid.contentType(),
                valid.bytes().length,
                null,
                null);
    }

    public void delete(String key, String thumbnailKey) {
        storage.delete(key);
        if (thumbnailKey != null) {
            storage.delete(thumbnailKey);
        }
    }

    private ValidatedImage validate(MultipartFile file) {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().strip();
        if (file.isEmpty() || file.getSize() > MAX_SIZE) {
            throw new BusinessException(file.getSize() > MAX_SIZE
                    ? ErrorCode.FILE_TOO_LARGE : ErrorCode.UNSUPPORTED_FILE);
        }
        if (original.contains("/") || original.contains("\\")
                || original.chars().filter(ch -> ch == '.').count() != 1) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
        String extension = original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!Set.of("jpg", "jpeg", "png").contains(extension)) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!TYPES.contains(contentType)) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
        try {
            byte[] bytes = file.getBytes();
            Signature signature = signature(bytes);
            boolean extensionMatches = "png".equals(signature.extension())
                    ? "png".equals(extension)
                    : "jpg".equals(extension) || "jpeg".equals(extension);
            if (!signature.contentType().equals(contentType) || !extensionMatches) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            }
            verifyDimensionsBeforeDecode(bytes, signature);
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            }
            return new ValidatedImage(
                    bytes, original.replaceAll("[\\r\\n]", "_"), contentType, signature, image);
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
        }
    }

    private void verifyDimensionsBeforeDecode(byte[] bytes, Signature signature) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                long pixels = Math.multiplyExact((long) width, height);
                if (width < 100 || height < 100 || width > MAX_DIMENSION || height > MAX_DIMENSION
                        || pixels > MAX_PIXELS) {
                    throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
                }
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (("png".equals(signature.extension()) && !format.contains("png"))
                        || ("jpg".equals(signature.extension())
                        && !(format.contains("jpeg") || format.contains("jpg")))) {
                    throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
                }
            } catch (ArithmeticException exception) {
                throw new BusinessException(ErrorCode.UNSUPPORTED_FILE);
            } finally {
                reader.dispose();
            }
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
    private record ValidatedImage(
            byte[] bytes,
            String originalFilename,
            String contentType,
            Signature signature,
            BufferedImage image) {}

    public record UploadedImage(
            String key,
            String thumbnailKey,
            String originalFilename,
            String contentType,
            long size,
            String imageUrl,
            String thumbnailUrl) {}
}
