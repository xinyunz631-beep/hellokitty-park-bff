package com.example.hellokitty.adminconfig.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;

class AdminExportFileStorageTest {

    @TempDir
    private Path tempDir;

    @Test
    void writeKeepsReadableFileNameWithoutRandomUuid() throws Exception {
        AdminFileStorageProperties properties = new AdminFileStorageProperties();
        properties.setRootDirectory(tempDir);
        properties.setPublicBaseUrl("https://example.test/ng");
        AdminExportFileStorage storage = new AdminExportFileStorage(properties);

        AdminExportFileStorage.StoredExport storedExport = storage.write(
                "order-exports",
                "REC-20260626221212-01220DDF",
                "xlsx",
                "hello".getBytes()
        );

        String datePath = DateTimeFormatter.ofPattern("yyyy/MM/dd").format(LocalDate.now());
        assertThat(storedExport.objectKey())
                .isEqualTo("exports/order-exports/" + datePath + "/REC-20260626221212-01220DDF.xlsx");
        assertThat(storedExport.downloadUrl())
                .isEqualTo("https://example.test/ng/exports/order-exports/" + datePath
                        + "/REC-20260626221212-01220DDF.xlsx");
        assertThat(Files.readString(Path.of(storedExport.filePath()))).isEqualTo("hello");
    }

    @Test
    void writeStreamingWritesContentWithoutPreparingByteArray() throws Exception {
        AdminFileStorageProperties properties = new AdminFileStorageProperties();
        properties.setRootDirectory(tempDir);
        properties.setPublicBaseUrl("https://example.test/ng");
        AdminExportFileStorage storage = new AdminExportFileStorage(properties);

        AdminExportFileStorage.StoredExport storedExport = storage.writeStreaming(
                "member-exports",
                "MEM-20260627054633-CAF21EB1",
                "csv",
                outputStream -> outputStream.write("memberNo,memberName\nMBR-1,顾悠悠\n".getBytes(StandardCharsets.UTF_8))
        );

        String datePath = DateTimeFormatter.ofPattern("yyyy/MM/dd").format(LocalDate.now());
        assertThat(storedExport.objectKey())
                .isEqualTo("exports/member-exports/" + datePath + "/MEM-20260627054633-CAF21EB1.csv");
        assertThat(storedExport.downloadUrl())
                .isEqualTo("https://example.test/ng/exports/member-exports/" + datePath
                        + "/MEM-20260627054633-CAF21EB1.csv");
        assertThat(storedExport.fileSizeBytes()).isEqualTo(Files.size(Path.of(storedExport.filePath())));
        assertThat(Files.readString(Path.of(storedExport.filePath())))
                .isEqualTo("memberNo,memberName\nMBR-1,顾悠悠\n");
    }
}
