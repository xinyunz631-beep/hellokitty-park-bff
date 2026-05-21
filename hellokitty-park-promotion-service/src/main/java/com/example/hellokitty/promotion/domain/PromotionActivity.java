package com.example.hellokitty.promotion.domain;

/**
 * Mock 阶段使用的促销活动模型，字段与数据库活动主表保持同名语义。
 */
public record PromotionActivity(
        String activityNo,
        PromotionSceneType sceneType,
        String activityName,
        String discountType,
        String targetScope,
        String targetId,
        long thresholdAmountCent,
        long discountAmountCent,
        int discountPercent,
        long maxDiscountCent,
        String mutualGroupCode,
        boolean holidayAvailable,
        boolean stackable,
        boolean itemOccupy,
        int priority
) {
}
