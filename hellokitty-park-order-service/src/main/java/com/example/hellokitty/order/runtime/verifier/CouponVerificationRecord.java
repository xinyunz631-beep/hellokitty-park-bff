package com.example.hellokitty.order.runtime.verifier;

import java.time.OffsetDateTime;

/**
 * 核销记录持久化模型。
 */
public record CouponVerificationRecord(
        String verificationNo,
        String couponCode,
        String couponName,
        String status,
        String operatorAccountNo,
        String operatorName,
        String deviceNo,
        String vendorCode,
        String vendorMessage,
        String vendorTransaction,
        String vendorReference,
        String message,
        OffsetDateTime recordedAt
) {
}
