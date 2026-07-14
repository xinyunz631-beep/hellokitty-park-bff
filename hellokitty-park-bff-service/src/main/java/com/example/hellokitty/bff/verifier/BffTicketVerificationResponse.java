package com.example.hellokitty.bff.verifier;

/**
 * 商米快速通票码核销结果和记录响应。
 */
public record BffTicketVerificationResponse(
        String verificationNo,
        String couponCode,
        String couponName,
        String status,
        String operatorName,
        long verifiedAt,
        String message,
        String effectiveStatus
) {
}
