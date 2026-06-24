package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 后台账号视图。
 */
@Schema(description = "后台账号视图")
public record AdminAccessAccountView(
        String accountNo,
        String username,
        String displayName,
        String phone,
        String email,
        String status,
        boolean superAdmin,
        String remark,
        List<String> roleCodes,
        List<String> roleNames,
        OffsetDateTime lastLoginAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
