package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * 小程序成长值流水。
 */
public record CrmMemberGrowthRecordView(
        String id,
        String title,
        long value,
        OffsetDateTime occurredAt
) {
}
