package com.example.hellokitty.common.purchase;

import java.time.OffsetDateTime;

/**
 * CMS 资源位对外展示模型。
 */
public record CmsResourceSlotView(
        String slotNo,
        String sceneType,
        String pageCode,
        String slotCode,
        String slotName,
        String imageUrl,
        String mobileImageUrl,
        String linkType,
        String linkTarget,
        int sortOrder,
        String status,
        boolean holidayAvailable,
        OffsetDateTime startAt,
        OffsetDateTime endAt,
        String description
) {
}
