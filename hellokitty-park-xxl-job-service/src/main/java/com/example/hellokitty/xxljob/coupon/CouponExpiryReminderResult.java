package com.example.hellokitty.xxljob.coupon;

import java.time.LocalDate;

/**
 * XXL-JOB 会员券到期提醒扫描结果。
 */
public record CouponExpiryReminderResult(
        LocalDate targetDate,
        long candidateCount,
        int queuedCount,
        boolean dryRun
) {
}
