package com.example.hellokitty.adminconfig.dto.governance;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 后台操作审计日志视图。
 */
@Schema(description = "后台操作审计日志视图")
public record AdminGovernanceAuditLogView(
        String auditId,
        String operatorAccountNo,
        String operatorUsername,
        String operatorDisplayName,
        String action,
        String objectType,
        String objectId,
        String requestMethod,
        String requestPath,
        String requestQuery,
        Integer httpStatus,
        boolean success,
        String errorCode,
        String errorMessage,
        String clientIp,
        String userAgent,
        String traceId,
        OffsetDateTime occurredAt,
        Long durationMs
) {
}
