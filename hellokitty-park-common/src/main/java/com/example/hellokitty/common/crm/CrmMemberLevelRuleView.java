package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * CRM 会员等级规则展示模型。
 */
public record CrmMemberLevelRuleView(
        String levelCode,
        String levelName,
        int levelNo,
        long growthThreshold,
        String badgeColor,
        String iconUrl,
        int sortOrder,
        String status,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
