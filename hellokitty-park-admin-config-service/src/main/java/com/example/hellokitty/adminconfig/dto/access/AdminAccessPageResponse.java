package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 管理后台分页响应。
 */
@Schema(description = "管理后台分页响应")
public record AdminAccessPageResponse<T>(
        List<T> items,
        long total,
        int page,
        int size
) {
}
