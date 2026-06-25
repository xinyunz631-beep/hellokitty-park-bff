package com.example.hellokitty.adminconfig.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * 管理平台文件存储配置。
 */
@ConfigurationProperties(prefix = "hellokitty.admin.file-storage")
public class AdminFileStorageProperties {

    private Path rootDirectory = Path.of("/opt/hellokitty-park/static/ng");

    private String publicBaseUrl = "https://hellokitty-uat.yoursite.xin/ng";

    private long maxFileSize = 10L * 1024L * 1024L;

    public Path getRootDirectory() {
        return rootDirectory;
    }

    public void setRootDirectory(Path rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    public String getPublicBaseUrl() {
        return publicBaseUrl;
    }

    public void setPublicBaseUrl(String publicBaseUrl) {
        this.publicBaseUrl = publicBaseUrl;
    }

    public long getMaxFileSize() {
        return maxFileSize;
    }

    public void setMaxFileSize(long maxFileSize) {
        this.maxFileSize = maxFileSize;
    }
}
