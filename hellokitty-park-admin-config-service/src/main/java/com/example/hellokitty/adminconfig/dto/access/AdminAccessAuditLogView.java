package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 前端权限审计工作台兼容视图。
 */
@Schema(description = "前端权限审计工作台兼容视图")
public record AdminAccessAuditLogView(
        String auditId,
        String bizObjectType,
        String bizObjectNo,
        String action,
        String result,
        String riskLevel,
        String operator,
        OffsetDateTime operatedAt,
        String changeSummary,
        Map<String, String> changeBefore,
        Map<String, String> changeAfter,
        String remark,
        String ip,
        String deviceInfo,
        String requestSource,
        String resourceScope,
        String correlationId,
        String exportTaskId
) {
}
