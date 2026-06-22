package com.example.hellokitty.bff.crm;

/**
 * 小程序成长值页等级展示模型。
 */
public record BffCrmGrowthLevelView(
        String id,
        int levelNo,
        String name,
        long growthThreshold,
        String themeColor
) {
}
