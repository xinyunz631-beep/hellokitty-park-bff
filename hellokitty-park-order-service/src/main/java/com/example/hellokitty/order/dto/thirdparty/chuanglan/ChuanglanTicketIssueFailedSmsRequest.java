package com.example.hellokitty.order.dto.thirdparty.chuanglan;

import java.util.Map;

/**
 * 出票失败短信通知请求。
 */
public record ChuanglanTicketIssueFailedSmsRequest(
        String businessOrderNo,
        String phoneNumber,
        Map<String, String> templateParams
) {
}
