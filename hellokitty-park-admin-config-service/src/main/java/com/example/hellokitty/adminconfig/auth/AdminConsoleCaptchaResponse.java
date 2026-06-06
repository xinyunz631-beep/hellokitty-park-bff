package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管理后台图形验证码响应。
 */
@Schema(description = "管理后台图形验证码响应")
public record AdminConsoleCaptchaResponse(
        @Schema(description = "验证码标识，登录时随 captchaCode 一起提交")
        String captchaKey,

        @Schema(description = "PNG 图片 Base64，不包含 data:image/png;base64, 前缀")
        String imageBase64,

        @Schema(description = "验证码有效秒数")
        long expiresIn
) {
}
