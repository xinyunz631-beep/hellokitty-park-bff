package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台三方券库存 Mapper。
 */
@Mapper
public interface ThirdPartyCouponAdminMapper {

    long countTemplates(
            @Param("keyword") String keyword,
            @Param("providerCode") String providerCode,
            @Param("templateStatus") String templateStatus,
            @Param("publishStatus") String publishStatus
    );

    List<TemplateRow> findTemplates(
            @Param("keyword") String keyword,
            @Param("providerCode") String providerCode,
            @Param("templateStatus") String templateStatus,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    TemplateRow findTemplateByIdentity(@Param("identity") String identity);

    int insertTemplate(
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("couponName") String couponName,
            @Param("providerCode") String providerCode,
            @Param("providerName") String providerName,
            @Param("couponType") String couponType,
            @Param("templateStatus") String templateStatus,
            @Param("publishStatus") String publishStatus,
            @Param("faceValueCent") long faceValueCent,
            @Param("salePriceCent") long salePriceCent,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("validEndAt") OffsetDateTime validEndAt,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateTemplate(
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("couponName") String couponName,
            @Param("providerCode") String providerCode,
            @Param("providerName") String providerName,
            @Param("couponType") String couponType,
            @Param("templateStatus") String templateStatus,
            @Param("publishStatus") String publishStatus,
            @Param("faceValueCent") long faceValueCent,
            @Param("salePriceCent") long salePriceCent,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("validEndAt") OffsetDateTime validEndAt,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countBatches(
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("keyword") String keyword,
            @Param("batchStatus") String batchStatus,
            @Param("uploadStatus") String uploadStatus
    );

    List<BatchRow> findBatches(
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("keyword") String keyword,
            @Param("batchStatus") String batchStatus,
            @Param("uploadStatus") String uploadStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    BatchRow findBatchByIdentity(@Param("identity") String identity);

    int insertBatch(
            @Param("batchId") String batchId,
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("batchName") String batchName,
            @Param("providerBatchNo") String providerBatchNo,
            @Param("importFileName") String importFileName,
            @Param("batchStatus") String batchStatus,
            @Param("uploadStatus") String uploadStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateBatchImportResult(
            @Param("batchId") String batchId,
            @Param("batchStatus") String batchStatus,
            @Param("uploadStatus") String uploadStatus,
            @Param("totalCount") int totalCount,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateBatchOperation(
            @Param("batchId") String batchId,
            @Param("batchStatus") String batchStatus,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int voidAvailableCodesByBatch(
            @Param("batchId") String batchId,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int insertUploadRecord(
            @Param("uploadRecordId") String uploadRecordId,
            @Param("batchId") String batchId,
            @Param("fileName") String fileName,
            @Param("fileUrl") String fileUrl,
            @Param("status") String status,
            @Param("totalCount") int totalCount,
            @Param("successCount") int successCount,
            @Param("failCount") int failCount,
            @Param("failureSnapshot") String failureSnapshot,
            @Param("submitPayload") String submitPayload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countUploadRecords(
            @Param("batchId") String batchId,
            @Param("status") String status,
            @Param("keyword") String keyword
    );

    List<UploadRecordRow> findUploadRecords(
            @Param("batchId") String batchId,
            @Param("status") String status,
            @Param("keyword") String keyword,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    UploadRecordRow findUploadRecordByIdentity(@Param("uploadRecordId") String uploadRecordId);

    int insertCode(
            @Param("codeRecordId") String codeRecordId,
            @Param("batchId") String batchId,
            @Param("thirdPartyCouponId") String thirdPartyCouponId,
            @Param("couponCode") String couponCode,
            @Param("couponPassword") String couponPassword,
            @Param("externalCouponNo") String externalCouponNo,
            @Param("codeStatus") String codeStatus,
            @Param("validStartAt") OffsetDateTime validStartAt,
            @Param("validEndAt") OffsetDateTime validEndAt,
            @Param("payload") String payload,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countCodes(
            @Param("batchId") String batchId,
            @Param("keyword") String keyword,
            @Param("codeStatus") String codeStatus
    );

    List<CodeRow> findCodes(
            @Param("batchId") String batchId,
            @Param("keyword") String keyword,
            @Param("codeStatus") String codeStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    List<CodeRow> findCodesForExport(
            @Param("batchId") String batchId,
            @Param("keyword") String keyword,
            @Param("codeStatus") String codeStatus,
            @Param("limit") int limit
    );

    StatisticsRow statisticsByBatchId(@Param("batchId") String batchId);

    int insertExportTask(
            @Param("exportId") String exportId,
            @Param("exportType") String exportType,
            @Param("batchId") String batchId,
            @Param("uploadRecordId") String uploadRecordId,
            @Param("exportFormat") String exportFormat,
            @Param("status") String status,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("filtersSnapshot") String filtersSnapshot,
            @Param("columnsSnapshot") String columnsSnapshot,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    ExportTaskRow findExportTaskByIdentity(@Param("exportId") String exportId);

    int startExportTask(@Param("exportId") String exportId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    int completeExportTask(
            @Param("exportId") String exportId,
            @Param("status") String status,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("fileSizeBytes") Long fileSizeBytes,
            @Param("failureReason") String failureReason,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    record TemplateRow(
            String thirdPartyCouponId,
            String couponName,
            String providerCode,
            String providerName,
            String couponType,
            String templateStatus,
            String publishStatus,
            long faceValueCent,
            long salePriceCent,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt,
            String payload,
            String operator,
            int batchCount,
            long totalCount,
            long availableCount,
            long lockedCount,
            long usedCount,
            long voidedCount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record BatchRow(
            String batchId,
            String thirdPartyCouponId,
            String couponName,
            String providerCode,
            String providerName,
            String batchName,
            String providerBatchNo,
            String importFileName,
            String batchStatus,
            String uploadStatus,
            int totalCount,
            int successCount,
            int failCount,
            long availableCount,
            long lockedCount,
            long usedCount,
            long voidedCount,
            String payload,
            String operator,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record UploadRecordRow(
            String uploadRecordId,
            String batchId,
            String fileName,
            String fileUrl,
            String status,
            int totalCount,
            int successCount,
            int failCount,
            String failureSnapshot,
            String submitPayload,
            String operator,
            OffsetDateTime submittedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record CodeRow(
            String codeRecordId,
            String batchId,
            String thirdPartyCouponId,
            String couponCode,
            String couponPassword,
            String externalCouponNo,
            String codeStatus,
            OffsetDateTime validStartAt,
            OffsetDateTime validEndAt,
            String payload,
            String operator,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }

    record StatisticsRow(
            String batchId,
            String thirdPartyCouponId,
            long totalCount,
            long availableCount,
            long lockedCount,
            long usedCount,
            long voidedCount,
            long expiredCount,
            long failedCount
    ) {
    }

    record ExportTaskRow(
            String exportId,
            String exportType,
            String batchId,
            String uploadRecordId,
            String exportFormat,
            String status,
            String downloadUrl,
            String filePath,
            Long fileSizeBytes,
            String filtersSnapshot,
            String columnsSnapshot,
            String operator,
            OffsetDateTime finishedAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
