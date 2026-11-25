package com.example.hellokitty.adminconfig.mapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 组装会员券订阅消息所需的券实例、模板和会员微信身份字段。
 */
public record CouponNotificationCouponRow(
        String couponNo,
        String memberNo,
        String platform,
        String appId,
        String openId,
        String couponName,
        String couponType,
        BigDecimal discountPercent,
        Long discountAmountCent,
        String usageThresholdText,
        String applicableScopeText,
        String claimSourceText,
        OffsetDateTime issuedAt,
        OffsetDateTime validEndAt,
        String couponStatus
) {
}
