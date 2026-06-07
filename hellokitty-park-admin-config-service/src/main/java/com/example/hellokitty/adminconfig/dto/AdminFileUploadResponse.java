package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管理平台文件上传结果。
 */
@Schema(description = "管理平台文件上传结果")
public record AdminFileUploadResponse(
        @Schema(description = "存储类型", example = "LOCAL")
        String storageType,
        @Schema(description = "文件对象键", example = "2026/06/07/6d7e6c57aab84bbca6d215de8d85acb1.jpg")
        String objectKey,
        @Schema(description = "服务端文件名", example = "6d7e6c57aab84bbca6d215de8d85acb1.jpg")
        String fileName,
        @Schema(description = "上传时的原始文件名", example = "banner.jpg")
        String originalName,
        @Schema(description = "可公开访问的完整地址", example = "https://hellokitty-uat.yoursite.xin/ng/2026/06/07/6d7e6c57aab84bbca6d215de8d85acb1.jpg")
        String url,
        @Schema(description = "服务端识别的文件类型", example = "image/jpeg")
        String contentType,
        @Schema(description = "文件大小，单位字节", example = "35481")
        long size,
        @Schema(description = "文件 SHA-256")
        String sha256
) {
}
