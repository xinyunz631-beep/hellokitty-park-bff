package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.PromotionPublishRequest;
import com.example.hellokitty.adminconfig.dto.PromotionPublishResponse;
import com.example.hellokitty.adminconfig.mapper.AdminPromotionPublishLogMapper;
import com.example.hellokitty.common.redis.PromotionRedisKeys;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PromotionPublishServiceTest {

    @Test
    void holidayPublishShouldWriteRedisAndInsertLog() {
        AdminPromotionPublishLogMapper mapper = mock(AdminPromotionPublishLogMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.opsForList()).thenReturn(listOperations);

        PromotionPublishService service = new PromotionPublishService(
                mapper,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build()
        );

        PromotionPublishResponse response = service.publishIncremental(new PromotionPublishRequest(
                "holiday",
                "upsert",
                "dining",
                "HOLIDAY_DINING_20260505",
                202604270001L,
                Map.of(
                        "holidayDate", "2026-05-05",
                        "holidayName", "餐饮促销黑名单日",
                        "holidayType", "BLACKOUT_DAY",
                        "promotionAvailable", false
                ),
                "admin"
        ));

        String holidayKey = PromotionRedisKeys.holiday("DINING", "2026-05-05");
        assertThat(response.publishType()).isEqualTo("HOLIDAY");
        assertThat(response.redisKey()).isEqualTo(holidayKey);

        verify(valueOperations).set(eq(PromotionRedisKeys.config("HOLIDAY", "DINING", "HOLIDAY_DINING_20260505")), anyString());
        verify(valueOperations).set(eq(holidayKey), contains("\"promotionAvailable\":false"));
        verify(listOperations).leftPush(eq(PromotionRedisKeys.incrementalQueue()), contains("\"publishType\":\"HOLIDAY\""));
        verify(mapper).insertPublishLog(
                anyString(),
                eq("HOLIDAY"),
                eq("INCREMENTAL"),
                eq("UPSERT"),
                eq("DINING"),
                eq("HOLIDAY_DINING_20260505"),
                anyString(),
                eq(holidayKey),
                anyLong(),
                eq("SUCCESS"),
                eq(""),
                eq("admin"),
                any(OffsetDateTime.class)
        );
    }
}
