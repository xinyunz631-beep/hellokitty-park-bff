package com.example.hellokitty.thirdparty.repository;

import java.util.Map;

/**
 * 三方接口请求响应落库记录。
 */
public record ThirdPartyApiCallLogRecord(
        String vendor,
        String operation,
        String endpoint,
        String httpMethod,
        String businessOrderNo,
        Map<String, Object> requestPayload,
        Map<String, Object> responsePayload,
        String responseBody,
        String callStatus,
        String vendorCode,
        String errorCode,
        String errorMessage,
        long durationMs
) {
}
