package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Redis 不可用或测试环境下的空缓存实现。
 */
public class NoopPromotionHolidayCache implements PromotionHolidayCache {

    @Override
    public Optional<PromotionHolidayInfo> find(PromotionSceneType sceneType, LocalDate holidayDate) {
        return Optional.empty();
    }
}
