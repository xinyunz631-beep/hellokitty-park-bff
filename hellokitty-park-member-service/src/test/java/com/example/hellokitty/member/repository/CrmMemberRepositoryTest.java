package com.example.hellokitty.member.repository;

import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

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

    @Test
    void buildGrowthRuleIntroShouldDescribeNextLevelGap() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        Method method = CrmMemberRepository.class.getDeclaredMethod(
                "buildGrowthRuleIntro",
                CrmMemberProfileView.class,
                List.class
        );
        method.setAccessible(true);

        @SuppressWarnings("unchecked")
        List<String> intro = (List<String>) method.invoke(repository, profile(680), List.of(
                level("L1", "初级会员", 1, 0, "欢迎加入会员体系"),
                level("L2", "中级会员", 2, 6000, "享受更多权益")
        ));

        assertThat(intro).containsExactly(
                "成长值达到对应等级门槛后立即升级，等级门槛以当前会员等级配置为准。",
                "当前成长值 680，距离中级会员还差 5320。"
        );
    }

    @Test
    void buildGrowthRuleSectionsShouldAppendLevelDescription() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        Method method = CrmMemberRepository.class.getDeclaredMethod("buildGrowthRuleSections", List.class);
        method.setAccessible(true);

        @SuppressWarnings("unchecked")
        List<Object> sections = (List<Object>) method.invoke(repository, List.of(
                level("L3", "高级会员", 3, 30000, "可参与专属活动")
        ));

        assertThat(sections).singleElement().satisfies(section -> {
            assertThat(section).hasFieldOrPropertyWithValue("id", "L3");
            assertThat(section).hasFieldOrPropertyWithValue("title", "高级会员");
            assertThat(section).hasFieldOrPropertyWithValue("content", "成长值达到 30000 可升级为高级会员。可参与专属活动");
        });
    }

    @Test
    void memberCodeTokenShouldRotateByThirtySecondSlot() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        Method slotMethod = CrmMemberRepository.class.getDeclaredMethod("resolveMemberCodeSlotStart", OffsetDateTime.class);
        slotMethod.setAccessible(true);
        Method tokenMethod = CrmMemberRepository.class.getDeclaredMethod("buildMemberCodeToken", String.class, OffsetDateTime.class);
        tokenMethod.setAccessible(true);

        OffsetDateTime first = OffsetDateTime.parse("2026-06-22T10:20:17+08:00");
        OffsetDateTime second = OffsetDateTime.parse("2026-06-22T10:20:42+08:00");
        OffsetDateTime firstSlot = (OffsetDateTime) slotMethod.invoke(repository, first);
        OffsetDateTime secondSlot = (OffsetDateTime) slotMethod.invoke(repository, second);

        String firstToken = (String) tokenMethod.invoke(repository, "MBR_1", firstSlot);
        String secondToken = (String) tokenMethod.invoke(repository, "MBR_1", secondSlot);

        assertThat(firstSlot).isEqualTo(OffsetDateTime.parse("2026-06-22T10:20:00+08:00"));
        assertThat(secondSlot).isEqualTo(OffsetDateTime.parse("2026-06-22T10:20:30+08:00"));
        assertThat(firstToken).startsWith("MEMBER_CODE_TOKEN:");
        assertThat(secondToken).startsWith("MEMBER_CODE_TOKEN:");
        assertThat(secondToken).isNotEqualTo(firstToken);
    }

    @Test
    void memberCodeCacheTtlShouldNotExceedCurrentThirtySecondWindow() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build()
        );
        Method slotMethod = CrmMemberRepository.class.getDeclaredMethod("resolveMemberCodeSlotStart", OffsetDateTime.class);
        slotMethod.setAccessible(true);
        Method ttlMethod = CrmMemberRepository.class.getDeclaredMethod("resolveMemberCodeCacheTtl", OffsetDateTime.class, OffsetDateTime.class);
        ttlMethod.setAccessible(true);

        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:17+08:00");
        OffsetDateTime slotStart = (OffsetDateTime) slotMethod.invoke(repository, now);
        Duration ttl = (Duration) ttlMethod.invoke(repository, now, slotStart);

        assertThat(ttl).isGreaterThan(Duration.ofSeconds(0));
        assertThat(ttl).isLessThanOrEqualTo(Duration.ofSeconds(14));
    }

    @Test
    void resolveMemberCodeShouldUseReverseTokenCache() {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        JsonMapper objectMapper = JsonMapper.builder().findAndAddModules().build();
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                redisTemplate,
                objectMapper
        );
        String token = "MEMBER_CODE_TOKEN:7f8d9a";
        CrmMemberCodeResolveView cached = new CrmMemberCodeResolveView(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "openid-1",
                "测试用户",
                "13800000000",
                "411***********2639",
                "L2",
                "高级会员"
        );
        when(valueOperations.get(CrmRedisKeys.memberCodeReverse(token)))
                .thenReturn(writeJson(objectMapper, cached));

        CrmMemberCodeResolveView resolved = repository.resolveMemberCode(token);

        assertThat(resolved.memberNo()).isEqualTo("MBR_1");
        assertThat(resolved.externalUserId()).isEqualTo("openid-1");
        assertThat(resolved.levelName()).isEqualTo("高级会员");
    }

    private CrmMemberProfileView profile(long growthValue) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:00+08:00");
        return new CrmMemberProfileView(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "external-user",
                "测试用户",
                "https://example.com/avatar.png",
                "13800000000",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "scheme_family",
                "亲子成长方案",
                "L1",
                "初级会员",
                1,
                "#FFC23D",
                null,
                growthValue,
                "L2",
                "中级会员",
                6000L,
                128L,
                0,
                0,
                0L,
                "ENABLED",
                now,
                now
        );
    }

    private CrmMemberLevelRuleView level(String levelCode, String levelName, int levelNo, long growthThreshold, String description) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:00+08:00");
        return new CrmMemberLevelRuleView(
                levelCode,
                levelName,
                levelNo,
                growthThreshold,
                "#FFD54F",
                null,
                levelNo,
                "ENABLED",
                description,
                now,
                now
        );
    }

    private String writeJson(JsonMapper objectMapper, Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
