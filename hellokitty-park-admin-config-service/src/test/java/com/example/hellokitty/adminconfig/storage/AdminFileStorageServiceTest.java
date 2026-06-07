package com.example.hellokitty.adminconfig.storage;

import com.example.hellokitty.adminconfig.dto.AdminFileUploadResponse;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminFileStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void uploadsPngUsingDetectedTypeAndGeneratedName() throws Exception {
        AdminFileStorageService service = service(1024);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../banner.exe",
                "application/octet-stream",
                pngBytes()
        );

        AdminFileUploadResponse response = service.uploadImage(file);

        assertThat(response.storageType()).isEqualTo("LOCAL");
        assertThat(response.originalName()).isEqualTo("banner.exe");
        assertThat(response.contentType()).isEqualTo("image/png");
        assertThat(response.fileName()).endsWith(".png");
        assertThat(response.url()).isEqualTo("https://static.example.test/ng/" + response.objectKey());
        assertThat(response.sha256()).hasSize(64);
        assertThat(Files.readAllBytes(temporaryDirectory.resolve(response.objectKey()))).isEqualTo(pngBytes());
    }

    @Test
    void rejectsUnsupportedFileContent() {
        AdminFileStorageService service = service(1024);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "script.jpg",
                "image/jpeg",
                "<script>alert(1)</script>".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> service.uploadImage(file))
                .isInstanceOfSatisfying(BizException.class, exception ->
                        assertThat(exception.code()).isEqualTo("ADMIN_FILE_TYPE_NOT_ALLOWED"));
        assertThat(containsRegularFile()).isFalse();
    }

    @Test
    void rejectsFileLargerThanConfiguredLimit() {
        AdminFileStorageService service = service(7);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "banner.png",
                "image/png",
                pngBytes()
        );

        assertThatThrownBy(() -> service.uploadImage(file))
                .isInstanceOfSatisfying(BizException.class, exception ->
                        assertThat(exception.code()).isEqualTo("ADMIN_FILE_TOO_LARGE"));
        assertThat(containsRegularFile()).isFalse();
    }

    private AdminFileStorageService service(long maxFileSize) {
        AdminFileStorageProperties properties = new AdminFileStorageProperties();
        properties.setRootDirectory(temporaryDirectory);
        properties.setPublicBaseUrl("https://static.example.test/ng/");
        properties.setMaxFileSize(maxFileSize);
        return new AdminFileStorageService(properties);
    }

    private byte[] pngBytes() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x00
        };
    }

    private boolean containsRegularFile() {
        try (var paths = Files.walk(temporaryDirectory)) {
            return paths.anyMatch(Files::isRegularFile);
        } catch (Exception exception) {
            throw new IllegalStateException("读取测试目录失败", exception);
        }
    }
}
