package com.example.hellokitty.bff.file;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 小程序图片上传结果。
 */
@Schema(description = "小程序图片上传结果")
public record BffImageUploadResponse(
        @Schema(description = "可公开访问的图片 URL", example = "https://hellokitty-uat.yoursite.xin/ng/2026/06/08/demo.jpg")
        String imageUrl
) {
}
