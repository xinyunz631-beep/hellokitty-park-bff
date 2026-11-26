package com.example.hellokitty.xxljob.mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * 查找即将到期的会员券并写入 admin-config 通知 outbox。
 */
public interface CouponExpiryReminderMapper {

    /** 统计指定东八区自然日到期且仍可用的会员券。 */
    long countCandidates(@Param("targetDate") LocalDate targetDate);

    /** 幂等写入指定到期日的提醒事件。 */
    int enqueueExpiryReminders(@Param("targetDate") LocalDate targetDate);
}
