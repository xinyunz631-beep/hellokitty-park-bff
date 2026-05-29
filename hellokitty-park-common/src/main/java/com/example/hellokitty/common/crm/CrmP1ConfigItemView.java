package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * CRM P1 功能配置展示模型。
 */
public record CrmP1ConfigItemView(
        String itemNo,
        String itemType,
        String itemName,
        String subtitle,
        String imageUrl,
        String linkType,
        String linkTarget,
        Long priceCent,
        Long originalPriceCent,
        Integer pointsCost,
        Integer stockTotal,
        Integer stockAvailable,
        String badgeText,
        String tagText,
        int sortOrder,
        String status,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String extraPayload,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
