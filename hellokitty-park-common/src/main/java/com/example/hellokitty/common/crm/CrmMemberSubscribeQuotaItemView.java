package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * 单个订阅消息模板的可用次数视图。
 */
public record CrmMemberSubscribeQuotaItemView(
        String templateId,
        boolean hasQuota,
        int remainingCount,
        int totalGrantedCount,
        int totalConsumedCount,
        OffsetDateTime lastSubscribedAt,
        OffsetDateTime lastConsumedAt
) {
}
