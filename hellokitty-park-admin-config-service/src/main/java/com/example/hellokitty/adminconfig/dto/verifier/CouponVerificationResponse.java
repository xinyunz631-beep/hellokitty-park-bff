package com.example.hellokitty.adminconfig.dto.verifier;

/**
 * 核销结果和核销记录响应。
 */
public record CouponVerificationResponse(
        String verificationNo,
        String couponCode,
        String couponName,
        String status,
        String operatorName,
        long verifiedAt,
        String message
) {
}
