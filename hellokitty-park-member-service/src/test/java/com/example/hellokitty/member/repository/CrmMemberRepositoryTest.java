package com.example.hellokitty.member.repository;

import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmMemberRepositoryTest {

    @Test
    void lockKcoinItemShouldOnlyAcceptExchangeItems() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(jdbcTemplate.queryForObject(anyString(), any(RowMapper.class), eq("ITEM_EXCHANGE_1")))
                .thenThrow(new EmptyResultDataAccessException(1));

        Method method = CrmMemberRepository.class.getDeclaredMethod("lockKcoinItem", String.class);
        method.setAccessible(true);

        Throwable thrown = null;
        try {
            method.invoke(repository, "ITEM_EXCHANGE_1");
        } catch (InvocationTargetException exception) {
            thrown = exception.getCause();
        }

        assertThat(thrown).isInstanceOf(BizException.class);
        assertThat(((BizException) thrown).code()).isEqualTo("COUPON_EXCHANGE_CODE_INVALID");
        verify(jdbcTemplate).queryForObject(
                org.mockito.ArgumentMatchers.argThat(sql -> sql.contains("item_type = 'EXCHANGE'") && !sql.contains("COUPON")),
                any(RowMapper.class),
                eq("ITEM_EXCHANGE_1")
        );
    }
}
