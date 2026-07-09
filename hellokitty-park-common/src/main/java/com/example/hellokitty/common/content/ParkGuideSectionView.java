package com.example.hellokitty.common.content;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 小程序园区导览服务分区。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ParkGuideSectionView(
        String id,
        String title,
        String description,
        String imageSrc,
        String targetType,
        String targetValue,
        int sortOrder
) {
}
