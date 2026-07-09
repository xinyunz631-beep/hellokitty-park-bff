package com.example.hellokitty.adminconfig.storage;

import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * 管理后台导出文件统一写入 Nginx 静态目录。
 */
@Service
public class AdminExportFileStorage {

    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final AdminFileStorageProperties properties;

    public AdminExportFileStorage(AdminFileStorageProperties properties) {
        this.properties = properties;
    }

    public StoredExport writeCsv(String category, String filePrefix, String content) {
        return write(category, filePrefix, "csv", (content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
    }

    public StoredExport write(String category, String filePrefix, String extension, byte[] content) {
        byte[] safeContent = content == null ? new byte[0] : content;
        return writeStreaming(category, filePrefix, extension, outputStream -> outputStream.write(safeContent));
    }

    public StoredExport writeStreaming(String category, String filePrefix, String extension, StreamingWriter writer) {
        Path root = properties.getRootDirectory().toAbsolutePath().normalize();
        String safeCategory = cleanPathSegment(category);
        String safeExtension = cleanExtension(extension);
        String objectPrefix = "exports/" + safeCategory + "/" + DATE_PATH.format(LocalDate.now());
        String cleanPrefix = cleanPrefix(filePrefix);
        for (int attempt = 0; attempt < 100; attempt++) {
            String suffix = attempt == 0 ? "" : "-" + (attempt + 1);
            String fileName = cleanPrefix + suffix + "." + safeExtension;
            String objectKey = objectPrefix + "/" + fileName;
            Path target = root.resolve(objectKey).normalize();
            if (!target.startsWith(root)) {
                throw new IllegalStateException("导出文件目标路径配置非法");
            }
            try {
                Files.createDirectories(target.getParent());
                try (OutputStream outputStream = Files.newOutputStream(
                        target,
                        StandardOpenOption.CREATE_NEW,
                        StandardOpenOption.WRITE
                )) {
                    writer.write(outputStream);
                }
                return new StoredExport(objectKey, target.toString(), buildPublicUrl(objectKey), Files.size(target));
            } catch (FileAlreadyExistsException exception) {
                continue;
            } catch (IOException exception) {
                deleteQuietly(target);
                throw new BizException("ADMIN_EXPORT_FILE_WRITE_FAILED", "生成导出文件失败");
            } catch (RuntimeException exception) {
                deleteQuietly(target);
                throw exception;
            }
        }
        throw new BizException("ADMIN_EXPORT_FILE_WRITE_FAILED", "导出文件名已存在，请稍后重试");
    }

    private String buildPublicUrl(String objectKey) {
        String publicBaseUrl = properties.getPublicBaseUrl();
        if (!StringUtils.hasText(publicBaseUrl)) {
            throw new IllegalStateException("文件公开访问地址未配置");
        }
        return publicBaseUrl.replaceAll("/+$", "") + "/" + objectKey;
    }

    private String cleanPathSegment(String value) {
        if (!StringUtils.hasText(value)) {
            return "general";
        }
        return value.trim().replaceAll("[^A-Za-z0-9._-]", "-");
    }

    private String cleanPrefix(String value) {
        if (!StringUtils.hasText(value)) {
            return "admin-export";
        }
        String normalized = value.trim()
                .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "-")
                .replaceAll("\\s+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("^[.-]+|[.-]+$", "");
        return StringUtils.hasText(normalized) ? normalized : "admin-export";
    }

    private String cleanExtension(String value) {
        String normalized = StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : "csv";
        if (!normalized.matches("[a-z0-9]{1,12}")) {
            throw new BizException("ADMIN_EXPORT_FILE_EXTENSION_INVALID", "导出文件扩展名不合法");
        }
        return normalized;
    }

    private void deleteQuietly(Path target) {
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // 保留原始写入异常，避免清理失败掩盖真实原因。
        }
    }

    @FunctionalInterface
    public interface StreamingWriter {

        void write(OutputStream outputStream) throws IOException;
    }

    public record StoredExport(String objectKey, String filePath, String downloadUrl, long fileSizeBytes) {
    }
}
