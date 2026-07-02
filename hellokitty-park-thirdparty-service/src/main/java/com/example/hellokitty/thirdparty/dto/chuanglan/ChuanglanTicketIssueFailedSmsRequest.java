package com.example.hellokitty.thirdparty.dto.chuanglan;

import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/**
 * 出票失败短信通知请求。
 */
public record ChuanglanTicketIssueFailedSmsRequest(
        @NotBlank(message = "业务订单号不能为空")
        String businessOrderNo,
        @NotBlank(message = "短信接收手机号不能为空")
        String phoneNumber,
        Map<String, String> templateParams
) {
}
