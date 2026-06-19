package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * CRM 会员功能入口配置展示模型。
 */
public record CrmEntryConfigItemView(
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
        String templateNo,
        String couponTemplateId,
        String exchangeCode,
        Integer couponQuantity,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
