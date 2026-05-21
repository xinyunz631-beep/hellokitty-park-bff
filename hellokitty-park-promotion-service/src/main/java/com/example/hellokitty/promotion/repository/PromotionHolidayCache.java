package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.LocalDate;
import java.util.Optional;

/**
 * 节假日促销配置缓存。
 */
public interface PromotionHolidayCache {

    /**
     * 按场景和日期查询缓存中的节假日促销配置。
     */
    Optional<PromotionHolidayInfo> find(PromotionSceneType sceneType, LocalDate holidayDate);
}
