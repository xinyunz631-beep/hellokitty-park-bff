package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台导出下载中心 Mapper。
 */
@Mapper
public interface AdminExportCenterMapper {

    long countTasks(
            @Param("keyword") String keyword,
            @Param("bizDomain") String bizDomain,
            @Param("exportObject") String exportObject,
            @Param("status") String status,
            @Param("createdStartAt") OffsetDateTime createdStartAt,
            @Param("createdEndAt") OffsetDateTime createdEndAt
    );

    List<ExportTaskRow> findTasks(
            @Param("keyword") String keyword,
            @Param("bizDomain") String bizDomain,
            @Param("exportObject") String exportObject,
            @Param("status") String status,
            @Param("createdStartAt") OffsetDateTime createdStartAt,
            @Param("createdEndAt") OffsetDateTime createdEndAt,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ExportTaskRow findTaskByIdentity(@Param("taskId") String taskId);

    int insertGenericTask(
            @Param("taskId") String taskId,
            @Param("taskName") String taskName,
            @Param("bizDomain") String bizDomain,
            @Param("sourceModule") String sourceModule,
            @Param("exportObject") String exportObject,
            @Param("exportFormat") String exportFormat,
            @Param("status") String status,
            @Param("totalCount") long totalCount,
            @Param("fileName") String fileName,
            @Param("operatorName") String operatorName,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("failureReason") String failureReason,
            @Param("filtersSnapshot") String filtersSnapshot,
            @Param("columnsSnapshot") String columnsSnapshot,
            @Param("now") OffsetDateTime now
    );

    int completeGenericTask(
            @Param("taskId") String taskId,
            @Param("status") String status,
            @Param("totalCount") Long totalCount,
            @Param("downloadUrl") String downloadUrl,
            @Param("filePath") String filePath,
            @Param("fileSizeBytes") Long fileSizeBytes,
            @Param("failureReason") String failureReason,
            @Param("operatorName") String operatorName,
            @Param("now") OffsetDateTime now,
            @Param("expiresAt") OffsetDateTime expiresAt
    );

    int startGenericTask(@Param("taskId") String taskId, @Param("operatorName") String operatorName, @Param("now") OffsetDateTime now);

    int retryMemberTask(@Param("taskId") String taskId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    int retryMarketingTask(@Param("taskId") String taskId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    int retryThirdPartyTask(@Param("taskId") String taskId, @Param("operator") String operator, @Param("now") OffsetDateTime now);

    record ExportTaskRow(
            String taskId,
            String taskName,
            String bizDomain,
            String sourceModule,
            String exportObject,
            String exportFormat,
            String status,
            long totalCount,
            long processedCount,
            String fileName,
            String operatorName,
            String downloadUrl,
            String filePath,
            Long fileSizeBytes,
            String failureReason,
            String filtersSnapshot,
            String columnsSnapshot,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
