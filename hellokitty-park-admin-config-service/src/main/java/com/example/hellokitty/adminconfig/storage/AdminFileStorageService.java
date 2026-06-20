package com.example.hellokitty.adminconfig.storage;

import com.example.hellokitty.adminconfig.dto.AdminFileUploadResponse;
import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 将管理平台上传的图片保存到 Nginx 静态目录。
 */
@Service
public class AdminFileStorageService {

    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private static final int HEADER_LENGTH = 12;

    private static final int BUFFER_SIZE = 16 * 1024;

    private final AdminFileStorageProperties properties;

    public AdminFileStorageService(AdminFileStorageProperties properties) {
        this.properties = properties;
    }

    public AdminFileUploadResponse uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("ADMIN_FILE_EMPTY", "请选择需要上传的图片");
        }
        if (properties.getMaxFileSize() <= 0) {
            throw new IllegalStateException("文件上传大小限制必须大于 0");
        }
        if (file.getSize() > properties.getMaxFileSize()) {
            throw tooLarge("图片");
        }

        Path root = properties.getRootDirectory().toAbsolutePath().normalize();
        String datePath = DATE_PATH.format(LocalDate.now());
        Path directory = root.resolve(datePath).normalize();
        if (!directory.startsWith(root)) {
            throw new IllegalStateException("文件存储目录配置非法");
        }

        String temporaryName = ".upload-" + UUID.randomUUID() + ".tmp";
        Path temporaryFile = directory.resolve(temporaryName);
        try {
            Files.createDirectories(directory);
            StoredFile storedFile = writeTemporaryFile(file, temporaryFile);
            ImageType imageType = ImageType.detect(storedFile.header(), storedFile.headerLength());
            if (imageType == null) {
                throw new BizException(
                        "ADMIN_FILE_TYPE_NOT_ALLOWED",
                        "仅支持 JPEG、PNG、GIF、WebP 图片"
                );
            }

            String fileName = UUID.randomUUID().toString().replace("-", "") + imageType.extension();
            Path targetFile = directory.resolve(fileName).normalize();
            if (!targetFile.startsWith(root)) {
                throw new IllegalStateException("文件目标路径配置非法");
            }
            moveAtomically(temporaryFile, targetFile);

            String objectKey = datePath + "/" + fileName;
            return new AdminFileUploadResponse(
                    "LOCAL",
                    objectKey,
                    fileName,
                    cleanOriginalName(file.getOriginalFilename()),
                    buildPublicUrl(objectKey),
                    imageType.contentType(),
                    storedFile.size(),
                    storedFile.sha256()
            );
        } catch (BizException exception) {
            deleteQuietly(temporaryFile);
            throw exception;
        } catch (IOException exception) {
            deleteQuietly(temporaryFile);
            throw new BizException("ADMIN_FILE_STORAGE_ERROR", "图片保存失败，请稍后重试");
        }
    }

    public AdminFileUploadResponse uploadImportFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("ADMIN_FILE_EMPTY", "请选择需要上传的文件");
        }
        if (properties.getMaxFileSize() <= 0) {
            throw new IllegalStateException("文件上传大小限制必须大于 0");
        }
        if (file.getSize() > properties.getMaxFileSize()) {
            throw tooLarge("文件");
        }

        String originalName = cleanOriginalName(file.getOriginalFilename());
        if (!originalName.toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx")) {
            throw new BizException("ADMIN_FILE_TYPE_NOT_ALLOWED", "仅支持 XLSX 文件");
        }

        Path root = properties.getRootDirectory().toAbsolutePath().normalize();
        String datePath = DATE_PATH.format(LocalDate.now());
        String objectPrefix = "imports/third-party-coupons/" + datePath;
        Path directory = root.resolve(objectPrefix).normalize();
        if (!directory.startsWith(root)) {
            throw new IllegalStateException("文件存储目录配置非法");
        }

        String temporaryName = ".upload-" + UUID.randomUUID() + ".tmp";
        Path temporaryFile = directory.resolve(temporaryName);
        try {
            Files.createDirectories(directory);
            StoredFile storedFile = writeTemporaryFile(file, temporaryFile);
            String fileName = UUID.randomUUID().toString().replace("-", "") + ".xlsx";
            Path targetFile = directory.resolve(fileName).normalize();
            if (!targetFile.startsWith(root)) {
                throw new IllegalStateException("文件目标路径配置非法");
            }
            moveAtomically(temporaryFile, targetFile);

            String objectKey = objectPrefix + "/" + fileName;
            return new AdminFileUploadResponse(
                    "LOCAL",
                    objectKey,
                    fileName,
                    originalName,
                    buildPublicUrl(objectKey),
                    StringUtils.hasText(file.getContentType())
                            ? file.getContentType()
                            : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    storedFile.size(),
                    storedFile.sha256()
            );
        } catch (BizException exception) {
            deleteQuietly(temporaryFile);
            throw exception;
        } catch (IOException exception) {
            deleteQuietly(temporaryFile);
            throw new BizException("ADMIN_FILE_STORAGE_ERROR", "文件保存失败，请稍后重试");
        }
    }

    private StoredFile writeTemporaryFile(MultipartFile file, Path temporaryFile) throws IOException {
        MessageDigest digest = sha256Digest();
        byte[] header = new byte[HEADER_LENGTH];
        int headerLength = 0;
        long total = 0;

        try (InputStream input = file.getInputStream();
             OutputStream output = Files.newOutputStream(
                     temporaryFile,
                     StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE
             )) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > properties.getMaxFileSize()) {
                    throw tooLarge("图片");
                }
                if (headerLength < HEADER_LENGTH) {
                    int copyLength = Math.min(read, HEADER_LENGTH - headerLength);
                    System.arraycopy(buffer, 0, header, headerLength, copyLength);
                    headerLength += copyLength;
                }
                digest.update(buffer, 0, read);
                output.write(buffer, 0, read);
            }
        }

        if (total == 0) {
            throw new BizException("ADMIN_FILE_EMPTY", "请选择需要上传的图片");
        }
        return new StoredFile(header, headerLength, total, HexFormat.of().formatHex(digest.digest()));
    }

    private MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("当前 Java Runtime 不支持 SHA-256", exception);
        }
    }

    private void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target);
        }
    }

    private String buildPublicUrl(String objectKey) {
        String publicBaseUrl = properties.getPublicBaseUrl();
        if (!StringUtils.hasText(publicBaseUrl)) {
            throw new IllegalStateException("文件公开访问地址未配置");
        }
        return publicBaseUrl.replaceAll("/+$", "") + "/" + objectKey;
    }

    private String cleanOriginalName(String originalName) {
        if (!StringUtils.hasText(originalName)) {
            return "image";
        }
        try {
            String cleanName = Path.of(originalName).getFileName().toString();
            return cleanName.length() <= 255 ? cleanName : cleanName.substring(cleanName.length() - 255);
        } catch (InvalidPathException exception) {
            return "image";
        }
    }

    private BizException tooLarge() {
        long maxMegabytes = properties.getMaxFileSize() / 1024L / 1024L;
        return tooLarge("图片");
    }

    private BizException tooLarge(String subject) {
        long maxMegabytes = properties.getMaxFileSize() / 1024L / 1024L;
        return new BizException("ADMIN_FILE_TOO_LARGE", subject + "大小不能超过 " + maxMegabytes + "MB");
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 临时文件清理失败不覆盖原始业务异常。
        }
    }

    private record StoredFile(byte[] header, int headerLength, long size, String sha256) {
    }

    private enum ImageType {
        JPEG(".jpg", "image/jpeg"),
        PNG(".png", "image/png"),
        GIF(".gif", "image/gif"),
        WEBP(".webp", "image/webp");

        private final String extension;

        private final String contentType;

        ImageType(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }

        public String extension() {
            return extension;
        }

        public String contentType() {
            return contentType;
        }

        static ImageType detect(byte[] header, int length) {
            if (length >= 3
                    && unsigned(header[0]) == 0xFF
                    && unsigned(header[1]) == 0xD8
                    && unsigned(header[2]) == 0xFF) {
                return JPEG;
            }
            if (length >= 8 && Arrays.equals(
                    Arrays.copyOf(header, 8),
                    new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}
            )) {
                return PNG;
            }
            if (length >= 6) {
                String signature = new String(header, 0, 6, java.nio.charset.StandardCharsets.US_ASCII);
                if ("GIF87a".equals(signature) || "GIF89a".equals(signature)) {
                    return GIF;
                }
            }
            if (length >= 12
                    && asciiEquals(header, 0, "RIFF")
                    && asciiEquals(header, 8, "WEBP")) {
                return WEBP;
            }
            return null;
        }

        private static int unsigned(byte value) {
            return value & 0xFF;
        }

        private static boolean asciiEquals(byte[] source, int offset, String value) {
            byte[] expected = value.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            for (int index = 0; index < expected.length; index++) {
                if (source[offset + index] != expected[index]) {
                    return false;
                }
            }
            return true;
        }
    }
}
