package com.example.hellokitty.common.content;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 小程序园区导览页模型。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ParkGuidePageView(
        String title,
        String imageSrc,
        String description,
        List<ParkGuideSectionView> sections
) {
}
