package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.AdminFileUploadResponse;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.BatchRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.TemplateRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.UploadRecordRow;
import com.example.hellokitty.adminconfig.service.AdminExportTaskDispatcher;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage;
import com.example.hellokitty.adminconfig.storage.AdminExportFileStorage.StoredExport;
import com.example.hellokitty.adminconfig.storage.AdminFileStorageService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayOutputStream;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ThirdPartyCouponAdminRepositoryTest {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ThirdPartyCouponAdminMapper mapper = mock(ThirdPartyCouponAdminMapper.class);

    private final AdminFileStorageService fileStorageService = mock(AdminFileStorageService.class);

    private final AdminExportTaskDispatcher exportTaskDispatcher = mock(AdminExportTaskDispatcher.class);

    private final AdminExportFileStorage exportStorage = mock(AdminExportFileStorage.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ThirdPartyCouponAdminRepository repository =
            new ThirdPartyCouponAdminRepository(mapper, objectMapper, fileStorageService, exportTaskDispatcher, exportStorage);

    @Test
    void createTemplateGeneratesNumericTemplateIdWhenMissing() {
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.insertTemplate(anyString(), eq("三方兑换券"), eq("vendor"), eq("供应商"), eq("exchange"),
                eq("draft"), eq("draft"), eq(1000L), eq(0L), any(), any(), anyString(), anyString(), any()))
                .thenReturn(1);
        when(mapper.findTemplateByIdentity(anyString())).thenReturn(templateRow(now));

        repository.createTemplate(Map.of(
                "couponName", "三方兑换券",
                "providerCode", "vendor",
                "providerName", "供应商",
                "faceValueCent", 1000
        ));

        ArgumentCaptor<String> templateId = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertTemplate(
                templateId.capture(),
                eq("三方兑换券"),
                eq("vendor"),
                eq("供应商"),
                eq("exchange"),
                eq("draft"),
                eq("draft"),
                eq(1000L),
                eq(0L),
                any(),
                any(),
                anyString(),
                anyString(),
                any()
        );
        assertThat(templateId.getValue()).matches("^5\\d{15}$");
    }

    @Test
    void createTemplateRejectsAlphabeticTemplateId() {
        assertThatThrownBy(() -> repository.createTemplate(Map.of(
                        "thirdPartyCouponId", "tpc_a60cb3eb0cc740afa5ef6acf7d87bade",
                        "couponName", "三方兑换券"
                )))
                .isInstanceOf(com.example.hellokitty.common.error.BizException.class)
                .hasMessageContaining("thirdPartyCouponId 必须为 12-16 位数字");
    }

    @Test
    void createBatchImportsProvidedCodesAndRecordsFailures() {
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findTemplateByIdentity("tpc_1")).thenReturn(templateRow(now));
        when(mapper.insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), anyString(),
                eq("draft"), eq("processing"), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-DUP"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(0);
        when(mapper.updateBatchImportResult(anyString(), eq("active"), eq("partialFailed"),
                eq(3), eq(1), eq(1), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("partialFailed"),
                eq(3), eq(1), eq(1), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.findBatchByIdentity(anyString())).thenReturn(batchRow(now));

        repository.createBatch("tpc_1", Map.of(
                "batchName", "六月三方券导入",
                "codes", List.of(
                        Map.of("couponCode", "CODE-001"),
                        Map.of("couponCode", "CODE-DUP"),
                        Map.of("remark", "缺券码")
                )
        ));

        verify(mapper).insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any());
        verify(mapper).insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-DUP"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any());
        ArgumentCaptor<String> failureSnapshot = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("partialFailed"),
                eq(3), eq(1), eq(1), failureSnapshot.capture(), anyString(), anyString(), any());
        assertThat(failureSnapshot.getValue())
                .contains("券码重复")
                .contains("券码不能为空")
                .contains("ADMIN_THIRD_PARTY_COUPON_CODE_DUPLICATED")
                .contains("ADMIN_THIRD_PARTY_COUPON_CODE_REQUIRED");
    }

    @Test
    void createBatchIgnoresRequestedStatusFields() throws Exception {
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findTemplateByIdentity("tpc_1")).thenReturn(templateRow(now));
        when(mapper.insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), anyString(),
                eq("draft"), eq("processing"), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.updateBatchImportResult(anyString(), eq("active"), eq("completed"),
                eq(1), eq(1), eq(0), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("completed"),
                eq(1), eq(1), eq(0), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.findBatchByIdentity(anyString())).thenReturn(batchRow(now));

        repository.createBatch("tpc_1", Map.of(
                "batchName", "六月三方券导入",
                "defaultCodeStatus", "voided",
                "uploadStatus", "completed",
                "syncStatus", "COMPLETED",
                "successCount", 99,
                "failCount", 88,
                "codes", List.of(
                        Map.of(
                                "couponCode", "CODE-001",
                                "codeStatus", "used",
                                "status", "locked"
                        )
                )
        ));

        verify(mapper).insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any());
        ArgumentCaptor<String> batchPayloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), anyString(),
                eq("draft"), eq("processing"), batchPayloadCaptor.capture(), anyString(), any());
        Map<String, Object> batchPayload = objectMapper.readValue(batchPayloadCaptor.getValue(), MAP_TYPE);
        assertThat(batchPayload)
                .doesNotContainKeys("defaultCodeStatus", "syncStatus", "successCount", "failCount", "failureCount");
        assertThat(batchPayload.get("batchStatus")).isEqualTo("draft");
        assertThat(batchPayload.get("uploadStatus")).isEqualTo("processing");
        assertThat(batchPayload.get("codes")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                .singleElement()
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .doesNotContainKeys("codeStatus", "status");
    }

    @Test
    void exportFailuresCreatesQueuedExportTask() {
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.findUploadRecordByIdentity("upload_1")).thenReturn(new UploadRecordRow(
                "upload_1",
                "batch_1",
                "codes.csv",
                null,
                "partialFailed",
                2,
                1,
                1,
                "[{\"rowNo\":2,\"couponCode\":\"\",\"errorMessage\":\"券码不能为空\",\"rawData\":{\"remark\":\"空行\"}}]",
                "{}",
                "tester",
                now,
                now,
                now,
                now
        ));
        when(mapper.insertExportTask(anyString(), eq("failures"), eq("batch_1"), eq("upload_1"),
                eq("csv"), eq("queued"), any(), any(), anyString(), anyString(), anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.exportFailures("upload_1", Map.of("operator", "tester"));

        assertThat(response.get("status")).isEqualTo("queued");
        assertThat(response.get("downloadUrl")).isNull();
        verify(exportTaskDispatcher).dispatchAfterCommit(anyString(), any());
    }

    @Test
    void createBatchByUploadParsesWorkbookAndReturnsFileMetadata() throws Exception {
        OffsetDateTime now = OffsetDateTime.now();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "third-party-codes.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                workbookBytes(List.of(
                        List.of("券码", "券密", "外部券码"),
                        List.of("CODE-001", "PWD-001", "EXT-001"),
                        List.of("CODE-002", "PWD-002", "EXT-002")
                ))
        );
        when(mapper.findTemplateByIdentity("tpc_1")).thenReturn(templateRow(now));
        when(fileStorageService.uploadImportFile(any())).thenReturn(new AdminFileUploadResponse(
                "LOCAL",
                "imports/third-party-coupons/2026/06/20/codes.xlsx",
                "codes.xlsx",
                "third-party-codes.xlsx",
                "https://example.test/ng/imports/third-party-coupons/2026/06/20/codes.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                file.getSize(),
                "sha256-demo"
        ));
        when(mapper.insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), eq("third-party-codes.xlsx"),
                eq("draft"), eq("processing"), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), anyString(), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.updateBatchImportResult(anyString(), eq("active"), eq("completed"),
                eq(2), eq(2), eq(0), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertUploadRecord(anyString(), anyString(), eq("third-party-codes.xlsx"),
                eq("https://example.test/ng/imports/third-party-coupons/2026/06/20/codes.xlsx"), eq("completed"),
                eq(2), eq(2), eq(0), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.findBatchByIdentity(anyString())).thenReturn(batchRow(now));

        Map<String, Object> response = repository.createBatchByUpload("tpc_1", Map.of("batchName", "文件导入批次"), file);

        verify(fileStorageService).uploadImportFile(any());
        verify(mapper).insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), eq("PWD-001"), eq("EXT-001"),
                eq("available"), any(), any(), anyString(), anyString(), any());
        verify(mapper).insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-002"), eq("PWD-002"), eq("EXT-002"),
                eq("available"), any(), any(), anyString(), anyString(), any());
        ArgumentCaptor<String> batchPayloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), eq("third-party-codes.xlsx"),
                eq("draft"), eq("processing"), batchPayloadCaptor.capture(), anyString(), any());
        Map<String, Object> batchPayload = objectMapper.readValue(batchPayloadCaptor.getValue(), MAP_TYPE);
        assertThat(batchPayload.get("fileId")).isEqualTo("imports/third-party-coupons/2026/06/20/codes.xlsx");
        assertThat(batchPayload.get("fileHash")).isEqualTo("sha256-demo");
        assertThat(batchPayload.get("uploadRecordId")).isNotNull();
        assertThat(batchPayload.get("traceId")).isNotNull();
        assertThat(batchPayload.get("uploadRows")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(2);
        assertThat(response.get("batchId")).isEqualTo("batch_1");
    }

    @Test
    void createBatchByUploadRecordsFailuresAndFailureFile() throws Exception {
        OffsetDateTime now = OffsetDateTime.now();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "third-party-codes.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                workbookBytes(List.of(
                        List.of("券码"),
                        List.of("CODE-001"),
                        List.of("CODE-DUP"),
                        List.of("")
                ))
        );
        when(mapper.findTemplateByIdentity("tpc_1")).thenReturn(templateRow(now));
        when(fileStorageService.uploadImportFile(any())).thenReturn(new AdminFileUploadResponse(
                "LOCAL", "imports/file.xlsx", "file.xlsx", "third-party-codes.xlsx", "https://example.test/file.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", file.getSize(), "sha256-demo"
        ));
        when(mapper.insertBatch(anyString(), eq("tpc_1"), anyString(), anyString(), anyString(),
                eq("draft"), eq("processing"), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-001"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertCode(anyString(), anyString(), eq("tpc_1"), eq("CODE-DUP"), any(), any(),
                eq("available"), any(), any(), anyString(), anyString(), any())).thenReturn(0);
        when(exportStorage.writeCsv(anyString(), anyString(), anyString()))
                .thenReturn(new StoredExport("exports/failures.csv", "/tmp/failures.csv", "https://example.test/failures.csv", 128L));
        when(mapper.updateBatchImportResult(anyString(), eq("active"), eq("partialFailed"),
                eq(3), eq(1), eq(0), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("partialFailed"),
                eq(3), eq(1), eq(0), anyString(), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.findBatchByIdentity(anyString())).thenReturn(batchRow(now));

        repository.createBatchByUpload("tpc_1", Map.of("batchName", "文件导入批次"), file);

        ArgumentCaptor<String> failureSnapshot = ArgumentCaptor.forClass(String.class);
        verify(mapper).insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("partialFailed"),
                eq(3), eq(1), eq(0), failureSnapshot.capture(), anyString(), anyString(), any());
        assertThat(failureSnapshot.getValue()).contains("ADMIN_THIRD_PARTY_COUPON_CODE_DUPLICATED");
        ArgumentCaptor<String> csv = ArgumentCaptor.forClass(String.class);
        verify(exportStorage).writeCsv(anyString(), anyString(), csv.capture());
        assertThat(csv.getValue()).contains("failureCode").contains("canRetry").contains("券码重复");
    }

    @Test
    void createBatchByUploadRejectsNonXlsxFile() {
        MockMultipartFile file = new MockMultipartFile("file", "codes.csv", "text/csv", "couponCode\nCODE-001\n".getBytes());
        when(mapper.findTemplateByIdentity("tpc_1")).thenReturn(templateRow(OffsetDateTime.now()));
        when(fileStorageService.uploadImportFile(any()))
                .thenThrow(new com.example.hellokitty.common.error.BizException("ADMIN_FILE_TYPE_NOT_ALLOWED", "仅支持 XLSX 文件"));

        assertThatThrownBy(() -> repository.createBatchByUpload("tpc_1", Map.of("batchName", "文件导入批次"), file))
                .hasMessageContaining("仅支持 XLSX 文件");
    }

    private byte[] workbookBytes(List<List<String>> rows) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("sheet1");
            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                var row = sheet.createRow(rowIndex);
                List<String> columns = rows.get(rowIndex);
                for (int columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
                    row.createCell(columnIndex).setCellValue(columns.get(columnIndex));
                }
            }
            workbook.write(outputStream);
            return outputStream.toByteArray();
        }
    }

    private TemplateRow templateRow(OffsetDateTime now) {
        return new TemplateRow(
                "tpc_1",
                "三方兑换券",
                "vendor",
                "供应商",
                "exchange",
                "enabled",
                "published",
                1000,
                0,
                null,
                null,
                "{\"thirdPartyCouponId\":\"tpc_1\",\"couponName\":\"三方兑换券\"}",
                "tester",
                0,
                0,
                0,
                0,
                0,
                0,
                now,
                now
        );
    }

    private BatchRow batchRow(OffsetDateTime now) {
        return new BatchRow(
                "batch_1",
                "tpc_1",
                "三方兑换券",
                "vendor",
                "供应商",
                "六月三方券导入",
                "",
                "",
                "active",
                "partialFailed",
                3,
                1,
                2,
                1,
                0,
                0,
                0,
                "{\"batchId\":\"batch_1\",\"thirdPartyCouponId\":\"tpc_1\"}",
                "tester",
                now,
                now
        );
    }
}
