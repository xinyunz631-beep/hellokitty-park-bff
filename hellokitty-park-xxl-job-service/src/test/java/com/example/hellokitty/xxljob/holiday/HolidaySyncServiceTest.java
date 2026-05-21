package com.example.hellokitty.xxljob.holiday;

import com.example.hellokitty.common.redis.PromotionRedisKeys;
import com.example.hellokitty.xxljob.config.HolidaySyncProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HolidaySyncServiceTest {

    @Test
    void syncYearsShouldSaveAndRefreshRedis() {
        HolidayProviderClient providerClient = year -> List.of(new HolidaySyncItem(
                LocalDate.of(year, 1, 1),
                "元旦",
                "LEGAL_HOLIDAY",
                true,
                "test",
                "测试数据"
        ));
        PromotionHolidaySyncRepository repository = mock(PromotionHolidaySyncRepository.class);
        when(repository.upsert(anyString(), any(HolidaySyncItem.class), anyLong(), any(OffsetDateTime.class))).thenReturn(1);
        when(repository.holidayNo(anyString(), any(HolidaySyncItem.class))).thenReturn("HOLIDAY_ALL_20260101");

        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        ListOperations<String, String> listOperations = mock(ListOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.opsForList()).thenReturn(listOperations);

        HolidaySyncService service = new HolidaySyncService(
                new HolidaySyncProperties(),
                providerClient,
                repository,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build()
        );

        HolidaySyncResult result = service.syncYears(List.of(2026));

        assertThat(result.fetchedCount()).isEqualTo(1);
        assertThat(result.savedCount()).isEqualTo(1);
        assertThat(result.cacheCount()).isEqualTo(1);
        verify(repository).upsert(eq("ALL"), any(HolidaySyncItem.class), anyLong(), any(OffsetDateTime.class));
        verify(valueOperations).set(eq(PromotionRedisKeys.holiday("ALL", "2026-01-01")), contains("\"holidayName\":\"元旦\""));
        verify(valueOperations).set(eq(PromotionRedisKeys.config("HOLIDAY", "ALL", "HOLIDAY_ALL_20260101")), contains("\"publishType\":\"HOLIDAY\""));
        verify(listOperations).leftPush(eq(PromotionRedisKeys.incrementalQueue()), contains("\"targetNo\":\"HOLIDAY_ALL_20260101\""));
    }
}
