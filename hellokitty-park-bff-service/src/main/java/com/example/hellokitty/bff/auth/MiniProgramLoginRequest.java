package com.example.hellokitty.bff.auth;

import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 小程序登录请求。
 *
 * @param platform 小程序渠道
 * @param code     前端通过 wx.login 或 my.getAuthCode 获取的临时 code
 * @param appId    可选兼容字段；未传时后端按 Nacos active-app 选择默认微信凭证
 */
public record MiniProgramLoginRequest(
        @NotNull(message = "小程序渠道不能为空")
        MiniProgramPlatform platform,

        @NotBlank(message = "登录 code 不能为空")
        String code,

        String appId
) {
}
