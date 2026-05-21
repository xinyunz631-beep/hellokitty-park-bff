package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.PromotionPublishRequest;
import com.example.hellokitty.adminconfig.dto.PromotionPublishResponse;
import com.example.hellokitty.adminconfig.mapper.AdminPromotionPublishLogMapper;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.PromotionRedisKeys;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 控制台促销配置增量发布服务。
 */
@Service
public class PromotionPublishService {

    private static final Logger log = LoggerFactory.getLogger(PromotionPublishService.class);

    private static final String PUBLISH_MODE = "INCREMENTAL";

    private final AdminPromotionPublishLogMapper publishLogMapper;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public PromotionPublishService(
            AdminPromotionPublishLogMapper publishLogMapper,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.publishLogMapper = publishLogMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 增量发布促销配置，写入 Redis 并记录发布流水。
     */
    @RateLimited(resource = "admin-config-promotion-publish-incremental")
    public PromotionPublishResponse publishIncremental(PromotionPublishRequest request) {
        String publishType = normalize(request.publishType(), "发布类型不能为空");
        String changeType = normalize(request.changeType(), "变更类型不能为空");
        String sceneType = normalize(request.sceneType(), "适用场景不能为空");
        String targetNo = request.targetNo().trim();
        long syncVersion = request.syncVersion() == null ? System.currentTimeMillis() : request.syncVersion();
        OffsetDateTime publishedAt = OffsetDateTime.now();
        String publishNo = nextNo();
        String redisKey = PromotionRedisKeys.config(publishType, sceneType, targetNo);
        Map<String, Object> event = buildEvent(request, publishNo, publishType, changeType, sceneType, targetNo, redisKey, syncVersion, publishedAt);
        String eventJson = toJson(event);

        try {
            redisTemplate.opsForValue().set(redisKey, eventJson);
            if ("HOLIDAY".equals(publishType)) {
                redisKey = syncHolidayToRedis(request, sceneType, syncVersion);
                event.put("redisKey", redisKey);
                eventJson = toJson(event);
            }
            redisTemplate.opsForList().leftPush(PromotionRedisKeys.incrementalQueue(), eventJson);
            publishLogMapper.insertPublishLog(
                    publishNo,
                    publishType,
                    PUBLISH_MODE,
                    changeType,
                    sceneType,
                    targetNo,
                    eventJson,
                    redisKey,
                    syncVersion,
                    "SUCCESS",
                    "",
                    publishedBy(request),
                    publishedAt
            );
            log.info("控制台促销配置增量发布成功 publishNo={} publishType={} sceneType={} targetNo={} syncVersion={}",
                    publishNo, publishType, sceneType, targetNo, syncVersion);
            return new PromotionPublishResponse(
                    publishNo,
                    PUBLISH_MODE,
                    publishType,
                    changeType,
                    sceneType,
                    targetNo,
                    redisKey,
                    syncVersion,
                    "SUCCESS",
                    publishedAt
            );
        } catch (Exception ex) {
            publishLogMapper.insertPublishLog(
                    publishNo,
                    publishType,
                    PUBLISH_MODE,
                    changeType,
                    sceneType,
                    targetNo,
                    eventJson,
                    redisKey,
                    syncVersion,
                    "FAILED",
                    ex.getMessage(),
                    publishedBy(request),
                    publishedAt
            );
            log.error("控制台促销配置增量发布失败 publishNo={} publishType={} sceneType={} targetNo={}",
                    publishNo, publishType, sceneType, targetNo, ex);
            throw new BizException("ADMIN_PROMOTION_SYNC_FAILED", "促销增量发布同步 Redis 失败");
        }
    }

    private Map<String, Object> buildEvent(
            PromotionPublishRequest request,
            String publishNo,
            String publishType,
            String changeType,
            String sceneType,
            String targetNo,
            String redisKey,
            long syncVersion,
            OffsetDateTime publishedAt
    ) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("publishNo", publishNo);
        event.put("publishMode", PUBLISH_MODE);
        event.put("publishType", publishType);
        event.put("changeType", changeType);
        event.put("sceneType", sceneType);
        event.put("targetNo", targetNo);
        event.put("syncVersion", syncVersion);
        event.put("redisKey", redisKey);
        event.put("payload", request.payload());
        event.put("publishedBy", publishedBy(request));
        event.put("publishedAt", publishedAt);
        return event;
    }

    private String syncHolidayToRedis(PromotionPublishRequest request, String sceneType, long syncVersion) {
        String holidayDate = requiredPayload(request, "holidayDate");
        Map<String, Object> holidayPayload = new LinkedHashMap<>(request.payload());
        holidayPayload.put("sceneType", sceneType);
        holidayPayload.put("holidayDate", holidayDate);
        holidayPayload.put("holidayName", requiredPayload(request, "holidayName"));
        holidayPayload.put("holidayType", requiredPayload(request, "holidayType"));
        holidayPayload.put("promotionAvailable", requiredPayloadValue(request, "promotionAvailable"));
        holidayPayload.put("syncVersion", syncVersion);
        String holidayRedisKey = PromotionRedisKeys.holiday(sceneType, holidayDate);
        redisTemplate.opsForValue().set(holidayRedisKey, toJson(holidayPayload));
        return holidayRedisKey;
    }

    private Object requiredPayloadValue(PromotionPublishRequest request, String key) {
        Object value = request.payload().get(key);
        if (value == null || !StringUtils.hasText(String.valueOf(value))) {
            throw new BizException("ADMIN_PROMOTION_PAYLOAD_INVALID", "发布配置缺少字段：" + key);
        }
        return value;
    }

    private String requiredPayload(PromotionPublishRequest request, String key) {
        return String.valueOf(requiredPayloadValue(request, key));
    }

    private String publishedBy(PromotionPublishRequest request) {
        return StringUtils.hasText(request.publishedBy()) ? request.publishedBy().trim() : "system";
    }

    private String normalize(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_PROMOTION_PUBLISH_INVALID", message);
        }
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new BizException("ADMIN_PROMOTION_PAYLOAD_INVALID", "发布配置不是合法 JSON");
        }
    }

    private String nextNo() {
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return "PUB" + date + random;
    }
}
