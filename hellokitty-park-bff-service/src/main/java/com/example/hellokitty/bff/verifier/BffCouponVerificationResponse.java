package com.example.hellokitty.bff.verifier;

/**
 * 商米核销结果和记录响应。
 */
public record BffCouponVerificationResponse(
        String verificationNo,
        String couponCode,
        String couponName,
        String status,
        String operatorName,
        long verifiedAt,
        String message
) {
}
