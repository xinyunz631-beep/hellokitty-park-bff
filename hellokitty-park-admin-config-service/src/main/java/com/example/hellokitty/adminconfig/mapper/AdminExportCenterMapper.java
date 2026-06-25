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
            String fileName,
            String operatorName,
            String downloadUrl,
            String failureReason,
            String filtersSnapshot,
            OffsetDateTime startedAt,
            OffsetDateTime finishedAt,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
