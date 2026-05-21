package com.example.hellokitty.xxljob.holiday;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.PromotionRedisKeys;
import com.example.hellokitty.xxljob.config.HolidaySyncProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 节假日同步业务。
 */
@Service
public class HolidaySyncService {

    private static final Logger log = LoggerFactory.getLogger(HolidaySyncService.class);

    private static final String DEFAULT_SCENE_TYPE = "ALL";

    private final HolidaySyncProperties properties;

    private final HolidayProviderClient holidayProviderClient;

    private final PromotionHolidaySyncRepository holidaySyncRepository;

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public HolidaySyncService(
            HolidaySyncProperties properties,
            HolidayProviderClient holidayProviderClient,
            PromotionHolidaySyncRepository holidaySyncRepository,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.holidayProviderClient = holidayProviderClient;
        this.holidaySyncRepository = holidaySyncRepository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 根据 XXL-JOB 参数同步。参数为空时同步今年和明年；支持 2026、2026,2027、2026-2028。
     */
    @Transactional
    public HolidaySyncResult syncByJobParam(String jobParam) {
        return syncYears(resolveYears(jobParam));
    }

    /**
     * 同步指定年份节假日。
     */
    @Transactional
    public HolidaySyncResult syncYears(List<Integer> years) {
        long syncVersion = System.currentTimeMillis();
        OffsetDateTime syncedAt = OffsetDateTime.now();
        int fetchedCount = 0;
        int savedCount = 0;
        int cacheCount = 0;

        for (Integer year : years) {
            List<HolidaySyncItem> items = holidayProviderClient.fetchYear(year);
            fetchedCount += items.size();
            for (HolidaySyncItem item : items) {
                savedCount += holidaySyncRepository.upsert(DEFAULT_SCENE_TYPE, item, syncVersion, syncedAt);
                refreshRedis(DEFAULT_SCENE_TYPE, item, syncVersion, syncedAt);
                cacheCount++;
            }
        }

        HolidaySyncResult result = new HolidaySyncResult(years, fetchedCount, savedCount, cacheCount);
        log.info("节假日同步完成 years={} fetchedCount={} savedCount={} cacheCount={}",
                years, fetchedCount, savedCount, cacheCount);
        return result;
    }

    List<Integer> resolveYears(String jobParam) {
        if (!StringUtils.hasText(jobParam)) {
            int currentYear = Year.now(ZoneId.of("Asia/Shanghai")).getValue();
            Set<Integer> years = new LinkedHashSet<>();
            if (properties.isSyncCurrentYear()) {
                years.add(currentYear);
            }
            if (properties.isSyncNextYear()) {
                years.add(currentYear + 1);
            }
            if (years.isEmpty()) {
                years.add(currentYear);
            }
            return new ArrayList<>(years);
        }

        Set<Integer> years = new LinkedHashSet<>();
        for (String segment : jobParam.split(",")) {
            String value = segment.trim();
            if (!StringUtils.hasText(value)) {
                continue;
            }
            if (value.contains("-")) {
                String[] range = value.split("-");
                if (range.length != 2) {
                    throw new BizException("HOLIDAY_SYNC_PARAM_INVALID", "节假日同步年份参数不正确");
                }
                int start = parseYear(range[0]);
                int end = parseYear(range[1]);
                if (end < start || end - start > 5) {
                    throw new BizException("HOLIDAY_SYNC_PARAM_INVALID", "节假日同步年份范围不能超过 5 年");
                }
                for (int year = start; year <= end; year++) {
                    years.add(year);
                }
            } else {
                years.add(parseYear(value));
            }
        }
        if (years.isEmpty()) {
            throw new BizException("HOLIDAY_SYNC_PARAM_INVALID", "节假日同步年份不能为空");
        }
        return new ArrayList<>(years);
    }

    private void refreshRedis(String sceneType, HolidaySyncItem item, long syncVersion, OffsetDateTime syncedAt) {
        String holidayNo = holidaySyncRepository.holidayNo(sceneType, item);
        Map<String, Object> holidayPayload = new LinkedHashMap<>();
        holidayPayload.put("sceneType", sceneType);
        holidayPayload.put("holidayDate", item.holidayDate().toString());
        holidayPayload.put("holidayName", item.holidayName());
        holidayPayload.put("holidayType", item.holidayType());
        holidayPayload.put("promotionAvailable", item.promotionAvailable());
        holidayPayload.put("syncVersion", syncVersion);

        Map<String, Object> event = new LinkedHashMap<>();
        event.put("publishNo", "JOB" + syncVersion);
        event.put("publishMode", "INCREMENTAL");
        event.put("publishType", "HOLIDAY");
        event.put("changeType", "UPSERT");
        event.put("sceneType", sceneType);
        event.put("targetNo", holidayNo);
        event.put("syncVersion", syncVersion);
        event.put("redisKey", PromotionRedisKeys.holiday(sceneType, item.holidayDate().toString()));
        event.put("payload", holidayPayload);
        event.put("publishedBy", "xxl-job");
        event.put("publishedAt", syncedAt);

        redisTemplate.opsForValue().set(PromotionRedisKeys.holiday(sceneType, item.holidayDate().toString()), toJson(holidayPayload));
        redisTemplate.opsForValue().set(PromotionRedisKeys.config("HOLIDAY", sceneType, holidayNo), toJson(event));
        redisTemplate.opsForList().leftPush(PromotionRedisKeys.incrementalQueue(), toJson(event));
    }

    private int parseYear(String value) {
        try {
            int year = Integer.parseInt(value.trim());
            if (year < 2000 || year > 2100) {
                throw new BizException("HOLIDAY_SYNC_PARAM_INVALID", "节假日同步年份超出允许范围");
            }
            return year;
        } catch (NumberFormatException exception) {
            throw new BizException("HOLIDAY_SYNC_PARAM_INVALID", "节假日同步年份必须是数字");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("HOLIDAY_SYNC_JSON_ERROR", "节假日同步数据序列化失败");
        }
    }
}
