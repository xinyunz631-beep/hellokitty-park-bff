package com.example.hellokitty.common.purchase;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 购票列表项对外展示模型。
 */
public record PurchaseMenuItemView(
        String menuNo,
        String sceneType,
        String menuName,
        String subtitle,
        String imageUrl,
        String linkType,
        String linkTarget,
        long priceCent,
        Long originalPriceCent,
        String badgeText,
        int sortOrder,
        String status,
        boolean holidayAvailable,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String description,
        String productType,
        String categorySection,
        String publishStatus,
        List<PurchasePackageItemView> packageItems
) {
}
