package com.example.hellokitty.member.runtime.crm;

import com.example.hellokitty.common.crm.CrmEntryConfigItemView;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CrmEntryRuntimeRepositoryTest {
    @Test
    void exchangeListShouldReflectUnpublishWithoutRedisReadOrWrite() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CrmEntryRuntimeRepository repository = new CrmEntryRuntimeRepository(jdbc, redis, JsonMapper.builder().build());
        CrmEntryConfigItemView enabled = item("ENABLED", 100);
        when(jdbc.query(anyString(), any(RowMapper.class), eq("EXCHANGE")))
                .thenReturn(List.of(enabled), List.of());

        assertThat(repository.findEntryConfigItems("exchange", true)).containsExactly(enabled);
        assertThat(repository.findEntryConfigItems("EXCHANGE", true)).isEmpty();

        verify(jdbc, times(2)).query(contains("status = 'ENABLED'"), any(RowMapper.class), eq("EXCHANGE"));
        verifyNoInteractions(redis);
    }

    @Test
    void exchangeAllListShouldReflectLatestStockWithoutCache() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CrmEntryRuntimeRepository repository = new CrmEntryRuntimeRepository(jdbc, redis, JsonMapper.builder().build());
        when(jdbc.query(anyString(), any(RowMapper.class), eq("EXCHANGE")))
                .thenReturn(List.of(item("ENABLED", 100)), List.of(item("DISABLED", 0)));

        assertThat(repository.findEntryConfigItems("EXCHANGE", false).getFirst().stockAvailable()).isEqualTo(100);
        CrmEntryConfigItemView latest = repository.findEntryConfigItems("EXCHANGE", false).getFirst();
        assertThat(latest.stockAvailable()).isZero();
        assertThat(latest.status()).isEqualTo("DISABLED");
        verifyNoInteractions(redis);
    }

    @Test
    void entryDetailShouldReflectUnpublishAndDeletionWithoutCache() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        CrmEntryRuntimeRepository repository = new CrmEntryRuntimeRepository(jdbc, redis, JsonMapper.builder().build());
        when(jdbc.queryForObject(anyString(), any(RowMapper.class), eq("HKP-EXCHANGE-001")))
                .thenReturn(item("ENABLED", 100), item("DISABLED", 0))
                .thenThrow(new EmptyResultDataAccessException(1));

        assertThat(repository.findEntryConfigItem("HKP-EXCHANGE-001").orElseThrow().status()).isEqualTo("ENABLED");
        assertThat(repository.findEntryConfigItem("HKP-EXCHANGE-001").orElseThrow().status()).isEqualTo("DISABLED");
        assertThat(repository.findEntryConfigItem("HKP-EXCHANGE-001")).isEmpty();
        verifyNoInteractions(redis);
    }

    private CrmEntryConfigItemView item(String status, int stock) {
        return new CrmEntryConfigItemView("HKP-EXCHANGE-001", "EXCHANGE", "HKP兑换商品",
                null, null, null, null, 19900L, 19900L, 199, 100, stock,
                null, null, 0, status, null, null, null, null, null, null, null, null, null, null);
    }
}
