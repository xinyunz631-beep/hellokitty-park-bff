package com.example.hellokitty.bff.storage;

import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BffFileStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void uploadsPngAndReturnsOnlyPublicUrl() throws Exception {
        BffFileStorageService service = service(1024);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                "application/octet-stream",
                pngBytes()
        );

        String imageUrl = service.uploadImage(file);

        assertThat(imageUrl).startsWith("https://static.example.test/ng/");
        assertThat(imageUrl).endsWith(".png");
        assertThat(containsRegularFile()).isTrue();
    }

    @Test
    void rejectsUnsupportedFileContent() {
        BffFileStorageService service = service(1024);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.jpg",
                "image/jpeg",
                "<script>alert(1)</script>".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> service.uploadImage(file))
                .isInstanceOfSatisfying(BizException.class, exception ->
                        assertThat(exception.code()).isEqualTo("BFF_FILE_TYPE_NOT_ALLOWED"));
        assertThat(containsRegularFile()).isFalse();
    }

    @Test
    void rejectsFileLargerThanConfiguredLimit() {
        BffFileStorageService service = service(7);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                "image/png",
                pngBytes()
        );

        assertThatThrownBy(() -> service.uploadImage(file))
                .isInstanceOfSatisfying(BizException.class, exception ->
                        assertThat(exception.code()).isEqualTo("BFF_FILE_TOO_LARGE"));
        assertThat(containsRegularFile()).isFalse();
    }

    private BffFileStorageService service(long maxFileSize) {
        BffFileStorageProperties properties = new BffFileStorageProperties();
        properties.setRootDirectory(temporaryDirectory);
        properties.setPublicBaseUrl("https://static.example.test/ng/");
        properties.setMaxFileSize(maxFileSize);
        return new BffFileStorageService(properties);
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
