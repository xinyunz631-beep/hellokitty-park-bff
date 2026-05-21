package com.example.hellokitty.promotion.domain;

import java.time.LocalDate;

/**
 * 节假日促销可用配置。
 *
 * @param sceneType           适用业务场景，ALL 表示全场景
 * @param holidayDate         节假日或特殊运营日期
 * @param holidayName         日期名称，例如劳动节、园区闭园日
 * @param holidayType         日期类型，例如 LEGAL_HOLIDAY、BLACKOUT_DAY
 * @param promotionAvailable  当天是否允许使用促销
 * @param syncVersion         控制台增量发布版本号
 */
public record PromotionHolidayInfo(
        PromotionSceneType sceneType,
        LocalDate holidayDate,
        String holidayName,
        String holidayType,
        boolean promotionAvailable,
        long syncVersion
) {
}
