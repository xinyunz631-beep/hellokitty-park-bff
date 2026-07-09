package com.example.hellokitty.common.crm;

/**
 * 小程序成长值页等级展示模型。
 */
public record CrmMemberGrowthLevelView(
        String id,
        int levelNo,
        String name,
        long growthThreshold,
        String themeColor
) {
}
