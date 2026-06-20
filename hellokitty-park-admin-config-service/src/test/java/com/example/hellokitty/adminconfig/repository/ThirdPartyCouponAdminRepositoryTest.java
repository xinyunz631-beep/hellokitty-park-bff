package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.BatchRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.TemplateRow;
import com.example.hellokitty.adminconfig.mapper.ThirdPartyCouponAdminMapper.UploadRecordRow;
import com.example.hellokitty.adminconfig.storage.AdminThirdPartyCouponExportStorage;
import com.example.hellokitty.adminconfig.storage.AdminThirdPartyCouponExportStorage.StoredExport;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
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

    private final AdminThirdPartyCouponExportStorage exportStorage = mock(AdminThirdPartyCouponExportStorage.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ThirdPartyCouponAdminRepository repository = new ThirdPartyCouponAdminRepository(mapper, objectMapper, exportStorage);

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
                eq(3), eq(1), eq(2), anyString(), anyString(), any())).thenReturn(1);
        when(mapper.insertUploadRecord(anyString(), anyString(), anyString(), any(), eq("partialFailed"),
                eq(3), eq(1), eq(2), anyString(), anyString(), anyString(), any())).thenReturn(1);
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
                eq(3), eq(1), eq(2), failureSnapshot.capture(), anyString(), anyString(), any());
        assertThat(failureSnapshot.getValue()).contains("券码重复").contains("券码不能为空");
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
    void exportFailuresWritesCsvAndExportTask() {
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
        when(exportStorage.writeCsv(eq("third-party-coupon-failures-upload_1"), anyString()))
                .thenReturn(new StoredExport("exports/failures.csv", "/tmp/failures.csv", "https://example.test/failures.csv"));
        when(mapper.insertExportTask(anyString(), eq("failures"), eq("batch_1"), eq("upload_1"),
                eq("csv"), eq("finished"), anyString(), anyString(), anyString(), anyString(), anyString(), any())).thenReturn(1);

        Map<String, Object> response = repository.exportFailures("upload_1", Map.of("operator", "tester"));

        ArgumentCaptor<String> csv = ArgumentCaptor.forClass(String.class);
        verify(exportStorage).writeCsv(eq("third-party-coupon-failures-upload_1"), csv.capture());
        assertThat(csv.getValue()).contains("rowNo,couponCode,errorMessage,rawData").contains("券码不能为空");
        assertThat(response.get("downloadUrl")).isEqualTo("https://example.test/failures.csv");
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
