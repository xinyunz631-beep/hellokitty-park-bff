package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * CRM 会员权益展示模型。
 */
public record CrmMemberBenefitView(
        String benefitNo,
        String levelCode,
        String benefitType,
        String benefitTitle,
        String benefitSummary,
        String iconUrl,
        String highlightText,
        int sortOrder,
        String status,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
