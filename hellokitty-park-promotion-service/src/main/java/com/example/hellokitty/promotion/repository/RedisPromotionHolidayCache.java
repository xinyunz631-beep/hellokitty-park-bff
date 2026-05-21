package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.common.redis.PromotionRedisKeys;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.Optional;

/**
 * 从 Redis 读取控制台增量发布后的节假日促销配置。
 */
@Component
public class RedisPromotionHolidayCache implements PromotionHolidayCache {

    private static final Logger log = LoggerFactory.getLogger(RedisPromotionHolidayCache.class);

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public RedisPromotionHolidayCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<PromotionHolidayInfo> find(PromotionSceneType sceneType, LocalDate holidayDate) {
        Optional<PromotionHolidayInfo> sceneConfig = read(PromotionRedisKeys.holiday(sceneType.name(), holidayDate.toString()));
        if (sceneConfig.isPresent()) {
            return sceneConfig;
        }
        return read(PromotionRedisKeys.holiday("ALL", holidayDate.toString()));
    }

    private Optional<PromotionHolidayInfo> read(String redisKey) {
        try {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (!StringUtils.hasText(value)) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(value, PromotionHolidayInfo.class));
        } catch (Exception ex) {
            log.warn("读取节假日促销 Redis 缓存失败 redisKey={} message={}", redisKey, ex.getMessage());
            return Optional.empty();
        }
    }
}
