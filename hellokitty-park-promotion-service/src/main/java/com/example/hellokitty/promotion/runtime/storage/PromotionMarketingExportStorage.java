package com.example.hellokitty.promotion.runtime.storage;

import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 管理后台三方券导出文件存储。
 */
@Service
public class PromotionMarketingExportStorage {

    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final PromotionRuntimeFileStorageProperties properties;

    public PromotionMarketingExportStorage(PromotionRuntimeFileStorageProperties properties) {
        this.properties = properties;
    }

    public StoredExport writeCsv(String filePrefix, String content) {
        Path root = properties.getRootDirectory().toAbsolutePath().normalize();
        String datePath = DATE_PATH.format(LocalDate.now());
        String objectKey = "exports/third-party-coupons/" + datePath + "/"
                + cleanPrefix(filePrefix) + "-" + UUID.randomUUID().toString().replace("-", "") + ".csv";
        Path target = root.resolve(objectKey).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalStateException("三方券导出文件目标路径配置非法");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(
                    target,
                    content == null ? "" : content,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE
            );
            return new StoredExport(objectKey, target.toString(), buildPublicUrl(objectKey));
        } catch (IOException exception) {
            throw new BizException("ADMIN_THIRD_PARTY_COUPON_EXPORT_FILE_FAILED", "三方券导出文件生成失败");
        }
    }

    private String buildPublicUrl(String objectKey) {
        String publicBaseUrl = properties.getPublicBaseUrl();
        if (!StringUtils.hasText(publicBaseUrl)) {
            throw new IllegalStateException("文件公开访问地址未配置");
        }
        return publicBaseUrl.replaceAll("/+$", "") + "/" + objectKey;
    }

    private String cleanPrefix(String value) {
        if (!StringUtils.hasText(value)) {
            return "third-party-coupon-export";
        }
        return value.trim().replaceAll("[^A-Za-z0-9._-]", "-");
    }

    public record StoredExport(String objectKey, String filePath, String downloadUrl) {
    }
}
