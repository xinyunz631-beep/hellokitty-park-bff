package com.example.hellokitty.adminconfig.mapper;

import java.time.LocalDate;

/**
 * 会员券订阅通知 outbox 事件行。
 */
public record CouponNotificationEventRow(
        String eventId,
        String couponNo,
        String eventType,
        LocalDate targetExpiryDate,
        String notificationStatus,
        Integer attemptCount
) {
}
