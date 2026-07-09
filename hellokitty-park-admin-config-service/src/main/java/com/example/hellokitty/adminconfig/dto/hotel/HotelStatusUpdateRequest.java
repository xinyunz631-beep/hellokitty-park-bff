package com.example.hellokitty.adminconfig.dto.hotel;

import jakarta.validation.constraints.NotBlank;

/**
 * 酒店资源发布状态变更请求。
 */
public record HotelStatusUpdateRequest(
        @NotBlank(message = "publishStatus 不能为空")
        String publishStatus,
        String operator
) {
}
