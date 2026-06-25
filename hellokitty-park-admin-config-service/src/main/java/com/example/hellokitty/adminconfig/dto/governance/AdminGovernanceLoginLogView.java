package com.example.hellokitty.adminconfig.dto.governance;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 后台登录日志视图。
 */
@Schema(description = "后台登录日志视图")
public record AdminGovernanceLoginLogView(
        String loginId,
        String username,
        String accountNo,
        String displayName,
        boolean success,
        String errorCode,
        String errorMessage,
        String clientIp,
        String userAgent,
        OffsetDateTime loginAt
) {
}
