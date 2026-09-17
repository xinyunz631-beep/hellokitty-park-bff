package com.example.hellokitty.member.repository;

import com.example.hellokitty.common.crm.CrmLegacyMemberBindRequest;
import com.example.hellokitty.common.crm.CrmMemberLevelRuleView;
import com.example.hellokitty.common.crm.CrmMemberCodeResolveView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.crm.CrmMemberProfileUpdateRequest;
import com.example.hellokitty.common.crm.CrmMemberProfileView;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.redis.CrmRedisKeys;
import com.example.hellokitty.member.mapper.CrmMemberLevelMapper;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrmMemberRepositoryTest {

    private final CrmMemberLevelMapper memberLevelMapper = mock(CrmMemberLevelMapper.class);

    @Test
    void lockKcoinItemShouldOnlyAcceptExchangeItems() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
    void kcoinBalanceShouldReadCardCoinAndActivityCentColumns() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        CrmMemberProfileView profile = profile("MBR_1", "wx-app", "openid-1", null);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.platform = ?") && sql.contains("p.external_user_id = ?")),
                any(RowMapper.class),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-1")
        )).thenReturn(profile);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null
                        && sql.contains("card_coin_balance_cent")
                        && sql.contains("activity_balance_cent")
                        && !sql.contains("points_balance")),
                any(RowMapper.class),
                eq("MBR_1")
        )).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            RowMapper<Object> mapper = invocation.getArgument(1);
            ResultSet resultSet = mock(ResultSet.class);
            when(resultSet.getLong("card_coin_balance_cent")).thenReturn(127123L);
            when(resultSet.getLong("activity_coin_balance_cent")).thenReturn(484364590L);
            when(resultSet.getLong("frozen_balance_cent")).thenReturn(594910L);
            when(resultSet.getObject("updated_at", OffsetDateTime.class))
                    .thenReturn(OffsetDateTime.parse("2026-07-03T14:15:08+08:00"));
            return mapper.mapRow(resultSet, 0);
        });

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );

        Map<String, Object> balance = repository.kcoinBalance(new CrmMemberIdentity("WECHAT", "wx-app", "openid-1"));

        assertThat(balance)
                .containsEntry("cardCoinBalanceCent", 127123L)
                .containsEntry("availableCardCoinCent", 127123L)
                .containsEntry("activityCoinBalanceCent", 484364590L)
                .containsEntry("availableActivityCoinCent", 484364590L)
                .containsEntry("frozenActivityCoinCent", 594910L);
        assertThat((BigDecimal) balance.get("availablePoints")).isEqualByComparingTo("1271.23");
    }

    @Test
    void withLevelInfoShouldPreserveLegacyL3WhenGrowthIsZero() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository,
                profile("LEGACY_LP00383093", "L3", "高级会员", 3, 0)
        );

        assertThat(result.levelCode()).isEqualTo("L3");
        assertThat(result.levelName()).isEqualTo("高级会员");
        assertThat(result.levelNo()).isEqualTo(3);
        assertThat(result.nextLevelCode()).isNull();
        verify(memberLevelMapper, never()).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void withLevelInfoShouldChooseNextLegacyLevelByLevelNo() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository,
                profile("LEGACY_LP00000001", "L2", "中级会员", 2, 0)
        );

        assertThat(result.levelCode()).isEqualTo("L2");
        assertThat(result.nextLevelCode()).isEqualTo("L3");
        assertThat(result.nextLevelName()).isEqualTo("高级会员");
        assertThat(result.nextLevelGrowth()).isEqualTo(30000L);
        verify(memberLevelMapper, never()).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void withLevelInfoShouldKeepGrowthBasedLevelCorrectionForRegularMembers() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository,
                profile("MBR_HKP_REGULAR", "L3", "高级会员", 3, 0)
        );

        assertThat(result.levelCode()).isEqualTo("L1");
        assertThat(result.nextLevelCode()).isEqualTo("L2");
        verify(memberLevelMapper).updateLevelIfUnchanged(
                eq("MBR_HKP_REGULAR"), eq("L1"), eq("L3"), eq(0L), any()
        );
    }

    @Test
    void withLevelInfoShouldPreserveManualL3WhenGrowthIsZero() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_MANUAL")).thenReturn("L3");

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_MANUAL", "L3", "高级会员", 3, 0)
        );

        assertThat(result.levelCode()).isEqualTo("L3");
        assertThat(result.levelName()).isEqualTo("高级会员");
        assertThat(result.growthValue()).isZero();
        assertThat(result.nextLevelCode()).isNull();
        verify(memberLevelMapper, never()).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void withLevelInfoShouldRestoreManualLevelAfterPreviousReadDowngrade() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_RESTORE")).thenReturn("L3");
        CrmMemberProfileView original = profile("MBR_HKP_RESTORE", "L1", "初级会员", 1, 0);

        CrmMemberProfileView result = invokeWithLevelInfo(repository, original);

        assertThat(result.levelCode()).isEqualTo("L3");
        assertThat(result.nextLevelCode()).isNull();
        verify(memberLevelMapper).updateLevelIfUnchanged("MBR_HKP_RESTORE", "L3", "L1", 0, original.updatedAt());
    }

    @Test
    void withLevelInfoShouldUpgradeBeyondManualFloorWithGrowth() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_GROWTH")).thenReturn("L2");

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_GROWTH", "L2", "中级会员", 2, 30000)
        );

        assertThat(result.levelCode()).isEqualTo("L3");
        assertThat(result.nextLevelCode()).isNull();
        verify(memberLevelMapper).updateLevelIfUnchanged(eq("MBR_HKP_GROWTH"), eq("L3"), eq("L2"), eq(30000L), any());
    }

    @Test
    void withLevelInfoShouldHonorLatestLowerManualLevel() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_MANUAL_CHANGE")).thenReturn("L3", "L2");

        CrmMemberProfileView before = invokeWithLevelInfo(
                repository, profile("MBR_HKP_MANUAL_CHANGE", "L3", "高级会员", 3, 0)
        );
        CrmMemberProfileView after = invokeWithLevelInfo(
                repository, profile("MBR_HKP_MANUAL_CHANGE", "L2", "中级会员", 2, 0)
        );

        assertThat(before.levelCode()).isEqualTo("L3");
        assertThat(after.levelCode()).isEqualTo("L2");
        assertThat(after.nextLevelCode()).isEqualTo("L3");
        verify(memberLevelMapper, never()).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void withLevelInfoShouldIgnoreManualLevelOutsideActiveRules() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_INACTIVE")).thenReturn("L4");

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_INACTIVE", "L1", "初级会员", 1, 6000)
        );

        assertThat(result.levelCode()).isEqualTo("L2");
        assertThat(result.nextLevelCode()).isEqualTo("L3");
    }

    @Test
    void withLevelInfoShouldIgnoreManualLevelOutsideCurrentMemberScheme() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_SCHEME")).thenReturn("L3");
        when(jdbcTemplate.queryForList(anyString(), eq(String.class), eq("HKP_BASIC_SCHEME"), eq("HKP_BASIC_SCHEME")))
                .thenReturn(List.of("L1", "L2"));

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_SCHEME", "L1", "初级会员", 1, 0, "HKP_BASIC_SCHEME")
        );

        assertThat(result.levelCode()).isEqualTo("L1");
        assertThat(result.nextLevelCode()).isEqualTo("L2");
    }

    @Test
    void withLevelInfoShouldAllowRefundDowngradeOnlyToManualFloor() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_REFUND")).thenReturn("L2");

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_REFUND", "L3", "高级会员", 3, 0)
        );

        assertThat(result.levelCode()).isEqualTo("L2");
        verify(memberLevelMapper).updateLevelIfUnchanged(eq("MBR_HKP_REFUND"), eq("L2"), eq("L3"), eq(0L), any());
    }

    @Test
    void withLevelInfoShouldUpgradeRegularMemberWithGrowth() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);

        CrmMemberProfileView result = invokeWithLevelInfo(
                repository, profile("MBR_HKP_AUTO", "L1", "初级会员", 1, 6000)
        );

        assertThat(result.levelCode()).isEqualTo("L2");
        verify(memberLevelMapper).updateLevelIfUnchanged(eq("MBR_HKP_AUTO"), eq("L2"), eq("L1"), eq(6000L), any());
    }

    @Test
    void withLevelInfoShouldReloadInsteadOfOverwritingConcurrentManualChange() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        when(memberLevelMapper.findLatestManualLevelCode("MBR_HKP_CONCURRENT")).thenReturn(null, "L3");
        CrmMemberProfileView original = profile("MBR_HKP_CONCURRENT", "L2", "中级会员", 2, 0);
        when(memberLevelMapper.updateLevelIfUnchanged("MBR_HKP_CONCURRENT", "L1", "L2", 0, original.updatedAt()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?")), any(RowMapper.class), eq("MBR_HKP_CONCURRENT")
        )).thenReturn(profile("MBR_HKP_CONCURRENT", "L3", "高级会员", 3, 0));

        CrmMemberProfileView result = invokeWithLevelInfo(repository, original);

        assertThat(result.levelCode()).isEqualTo("L3");
        verify(memberLevelMapper, times(1)).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void withLevelInfoShouldStopAfterOneConcurrentRetry() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        CrmMemberProfileView original = profile("MBR_HKP_RETRY", "L2", "中级会员", 2, 0);
        when(memberLevelMapper.updateLevelIfUnchanged("MBR_HKP_RETRY", "L1", "L2", 0, original.updatedAt()))
                .thenReturn(0);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?")), any(RowMapper.class), eq("MBR_HKP_RETRY")
        )).thenReturn(original);

        assertThatThrownBy(() -> invokeWithLevelInfo(repository, original))
                .isInstanceOf(InvocationTargetException.class)
                .hasCauseInstanceOf(BizException.class)
                .satisfies(exception -> assertThat(((BizException) exception.getCause()).code())
                        .isEqualTo("CRM_MEMBER_LEVEL_CONCURRENT_UPDATE"));
        verify(memberLevelMapper, times(2)).updateLevelIfUnchanged(any(), any(), any(), anyLong(), any());
    }

    @Test
    void buildGrowthRuleIntroShouldNotShowLowerLevelAfterManualUpgrade() throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        CrmMemberRepository repository = repositoryWithStandardLevels(jdbcTemplate);
        Method method = CrmMemberRepository.class.getDeclaredMethod("buildGrowthRuleIntro", CrmMemberProfileView.class, List.class);
        method.setAccessible(true);

        @SuppressWarnings("unchecked")
        List<String> intro = (List<String>) method.invoke(repository,
                profile("MBR_HKP_MANUAL", "L3", "高级会员", 3, 0), repository.findActiveLevels());

        assertThat(intro).contains("当前已为最高会员等级。");
        assertThat(intro).noneMatch(line -> line.contains("距离中级会员"));
    }

    @Test
    void buildGrowthRuleIntroShouldDescribeNextLevelGap() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
        String firstTokenAgain = (String) tokenMethod.invoke(repository, "MBR_1", firstSlot);
        String secondToken = (String) tokenMethod.invoke(repository, "MBR_1", secondSlot);

        assertThat(firstSlot).isEqualTo(OffsetDateTime.parse("2026-06-22T10:20:00+08:00"));
        assertThat(secondSlot).isEqualTo(OffsetDateTime.parse("2026-06-22T10:20:30+08:00"));
        assertThat(firstToken).matches("H:[0-9A-Z]{10}");
        assertThat(secondToken).matches("H:[0-9A-Z]{10}");
        assertThat(firstToken).hasSize(12);
        assertThat(firstTokenAgain).isEqualTo(firstToken);
        assertThat(secondToken).isNotEqualTo(firstToken);
    }

    @Test
    void memberCodeCacheTtlShouldNotExceedCurrentThirtySecondWindow() throws Exception {
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                mock(StringRedisTemplate.class),
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
    void memberCodeReverseMappingShouldRemainResolvableForThirtyMinutes() throws Exception {
        java.lang.reflect.Field field = CrmMemberRepository.class.getDeclaredField("MEMBER_CODE_RESOLVE_TTL");
        field.setAccessible(true);

        assertThat(field.get(null)).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void memberCodeReverseMappingShouldWriteShortToken() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        CrmMemberRepository repository = new CrmMemberRepository(
                mock(JdbcTemplate.class),
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );
        String canonicalToken = "H:7K3M9P2X5Q";
        CrmMemberCodeResolveView view = new CrmMemberCodeResolveView(
                "MBR_1", "WECHAT", "wx-app", "openid-1", "测试用户",
                "13800000000", "411***********2639", "L2", "高级会员"
        );
        Method method = CrmMemberRepository.class.getDeclaredMethod(
                "writeMemberCodeReverseAliases", String.class, CrmMemberCodeResolveView.class
        );
        method.setAccessible(true);

        method.invoke(repository, canonicalToken, view);

        verify(valueOperations).set(
                eq(CrmRedisKeys.memberCodeReverse(canonicalToken)), anyString(), eq(Duration.ofMinutes(30))
        );
    }

    @Test
    void addressCacheTtlShouldBeFiveMinutes() throws Exception {
        java.lang.reflect.Field field = CrmMemberRepository.class.getDeclaredField("ADDRESS_CACHE_TTL");
        field.setAccessible(true);

        assertThat(field.get(null)).isEqualTo(Duration.ofMinutes(5));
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
                objectMapper,
                memberLevelMapper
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

    @Test
    void updateProfileShouldSwitchToNewMemberWhenAuthorizedPhoneChanges() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        AtomicBoolean newProfileCreated = new AtomicBoolean(false);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-app", "openid-new");
        CrmMemberProfileView current = profile("MBR_PHONE_134", "wx-app", "openid-new", "13451896732");
        CrmMemberProfileView nextPhoneProfile = profile("MBR_PHONE_153", "wx-app", "openid-new", "15366055126");

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.platform = ?") && sql.contains("p.external_user_id = ?")),
                any(RowMapper.class),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new")
        )).thenAnswer(invocation -> newProfileCreated.get() ? nextPhoneProfile : current);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15366055126")
        )).thenThrow(new EmptyResultDataAccessException(1));
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("external_user_id = CONCAT('UNBOUND:'")),
                eq("MBR_PHONE_134")
        )).thenReturn(1);
        doAnswer(invocation -> {
            newProfileCreated.set(true);
            return 1;
        }).when(jdbcTemplate).update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_profile") && sql.contains("phone_country_code") && sql.contains("registered_at")),
                anyString(),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new"),
                isNull(),
                isNull(),
                eq("86"),
                eq("15366055126"),
                isNull(),
                isNull(),
                eq("UNKNOWN"),
                isNull(),
                isNull(),
                isNull(),
                isNull()
        );
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_stat")),
                eq("MBR_PHONE_153")
        )).thenReturn(1);

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );
        CrmMemberProfileView result = repository.updateProfile(
                identity,
                new CrmMemberProfileUpdateRequest(null, null, "15366055126", null, null, null, null, null, null, null)
        );

        assertThat(result.memberNo()).isEqualTo("MBR_PHONE_153");
        assertThat(result.phone()).isEqualTo("15366055126");
        assertThat(newProfileCreated).isTrue();
        verify(jdbcTemplate).update(
                argThat(sql -> sql != null && sql.contains("external_user_id = CONCAT('UNBOUND:'")),
                eq("MBR_PHONE_134")
        );
    }

    @Test
    void updateProfileShouldAutoBindLegacyProfileWhenPhoneAlreadyBelongsToLegacyMember() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        AtomicBoolean legacyIdentityAssigned = new AtomicBoolean(false);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-app", "openid-new");
        CrmMemberProfileView current = profile("MBR_NEW", "wx-app", "openid-new", null);
        CrmMemberProfileView legacyBefore = profile("MBR_LEGACY", "LEGACY_IMPORT", "LEGACY:LP0001", "15618789180");
        CrmMemberProfileView legacyAfter = profile("MBR_LEGACY", "wx-app", "openid-new", "15618789180");

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.platform = ?") && sql.contains("p.external_user_id = ?")),
                any(RowMapper.class),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new")
        )).thenAnswer(invocation -> legacyIdentityAssigned.get() ? legacyAfter : current);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15618789180")
        )).thenReturn(legacyBefore);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?") && sql.contains("p.deleted = FALSE")),
                any(RowMapper.class),
                eq("MBR_LEGACY")
        )).thenReturn(legacyAfter);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("app_id = 'MERGED'")),
                eq("MBR_NEW")
        )).thenReturn(1);
        doAnswer(invocation -> {
            legacyIdentityAssigned.set(true);
            return 1;
        }).when(jdbcTemplate).update(
                argThat(sql -> sql != null
                        && sql.contains("platform = ?")
                        && sql.contains("phone_country_code = ?")
                        && sql.contains("WHERE member_no = ?")),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new"),
                isNull(),
                isNull(),
                eq("86"),
                eq("15618789180"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq("MBR_LEGACY")
        );
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_legacy_member_bind")),
                eq("MBR_LEGACY"),
                eq("15618789180"),
                eq("LP0001")
        )).thenReturn(1);
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_stat")),
                eq("MBR_LEGACY")
        )).thenReturn(1);

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );
        CrmMemberProfileView result = repository.updateProfile(
                identity,
                new CrmMemberProfileUpdateRequest(null, null, "15618789180", null, null, null, null, null, null, null)
        );

        assertThat(result.memberNo()).isEqualTo("MBR_LEGACY");
        assertThat(result.phone()).isEqualTo("15618789180");
        assertThat(legacyIdentityAssigned).isTrue();
        verify(jdbcTemplate).queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15618789180")
        );
    }

    @Test
    void updateProfileShouldReturnLegacyProfileWhenTemporaryIdentityCacheIsStale() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        JsonMapper objectMapper = JsonMapper.builder().findAndAddModules().build();

        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-hkp-app", "openid-legacy-login");
        CrmMemberProfileView temporary = profile("MBR_HKP_TEMP", "wx-hkp-app", "openid-legacy-login", null);
        CrmMemberProfileView legacyBefore = profile("MBR_HKP_LEGACY", "LEGACY_IMPORT", "LEGACY:LP15366055126", "15366055126");
        CrmMemberProfileView legacyAfter = profile("MBR_HKP_LEGACY", "wx-hkp-app", "openid-legacy-login", "15366055126");
        when(valueOperations.get(CrmRedisKeys.memberProfile("WECHAT", "wx-hkp-app", "openid-legacy-login")))
                .thenReturn(writeJson(objectMapper, temporary));
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15366055126")
        )).thenReturn(legacyBefore);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?") && sql.contains("p.deleted = FALSE")),
                any(RowMapper.class),
                eq("MBR_HKP_LEGACY")
        )).thenReturn(legacyAfter);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("app_id = 'MERGED'")),
                eq("MBR_HKP_TEMP")
        )).thenReturn(1);
        when(jdbcTemplate.update(
                argThat(sql -> sql != null
                        && sql.contains("platform = ?")
                        && sql.contains("phone_country_code = ?")
                        && sql.contains("WHERE member_no = ?")),
                eq("WECHAT"),
                eq("wx-hkp-app"),
                eq("openid-legacy-login"),
                isNull(),
                isNull(),
                eq("86"),
                eq("15366055126"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq("MBR_HKP_LEGACY")
        )).thenReturn(1);
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_legacy_member_bind")),
                eq("MBR_HKP_LEGACY"),
                eq("15366055126"),
                eq("LP15366055126")
        )).thenReturn(1);
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_stat")),
                eq("MBR_HKP_LEGACY")
        )).thenReturn(1);

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                objectMapper,
                memberLevelMapper
        );
        CrmMemberProfileView result = repository.updateProfile(
                identity,
                new CrmMemberProfileUpdateRequest(null, null, "15366055126", null, null, null, null, null, null, null)
        );

        assertThat(result.memberNo()).isEqualTo("MBR_HKP_LEGACY");
        assertThat(result.phone()).isEqualTo("15366055126");
        verify(jdbcTemplate).queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?") && sql.contains("p.deleted = FALSE")),
                any(RowMapper.class),
                eq("MBR_HKP_LEGACY")
        );
    }

    @Test
    void bindLegacyMemberShouldRejectPhoneWhenNoMemberProfileFound() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-app", "openid-new");
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15618789180")
        )).thenThrow(new EmptyResultDataAccessException(1));

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );

        assertThatThrownBy(() -> repository.bindLegacyMember(new CrmLegacyMemberBindRequest(identity, "15618789180")))
                .isInstanceOf(BizException.class)
                .hasMessage("未查询到会员信息")
                .extracting("code")
                .isEqualTo("CRM_LEGACY_MEMBER_NOT_FOUND");
        verify(jdbcTemplate, never()).update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_legacy_member_bind")),
                any(),
                any(),
                any()
        );
        verify(jdbcTemplate, never()).update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_profile") && sql.contains("registered_at")),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void bindLegacyMemberShouldSucceedWhenPhoneAlreadyBelongsToCurrentMember() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-app", "openid-new");
        CrmMemberProfileView current = profile("MBR_CURRENT", "wx-app", "openid-new", "15618789180");

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15618789180")
        )).thenReturn(current);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.platform = ?") && sql.contains("p.external_user_id = ?")),
                any(RowMapper.class),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new")
        )).thenReturn(current);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );

        var result = repository.bindLegacyMember(new CrmLegacyMemberBindRequest(identity, "15618789180"));

        assertThat(result.bound()).isTrue();
        assertThat(result.memberNo()).isEqualTo("MBR_CURRENT");
        assertThat(result.phone()).isEqualTo("15618789180");
        assertThat(result.message()).isEqualTo("已绑定当前会员");
        verify(jdbcTemplate, never()).update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_legacy_member_bind")),
                any(),
                any(),
                any()
        );
    }

    @Test
    void bindLegacyMemberShouldAttachCurrentIdentityToMatchedMemberProfile() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);

        AtomicBoolean targetIdentityAssigned = new AtomicBoolean(false);
        CrmMemberIdentity identity = new CrmMemberIdentity("WECHAT", "wx-app", "openid-new");
        CrmMemberProfileView current = profile("MBR_NEW", "wx-app", "openid-new", null);
        CrmMemberProfileView targetBefore = profile("MBR_TARGET", "wx-other", "openid-other", "15618789180");
        CrmMemberProfileView targetAfter = profile("MBR_TARGET", "wx-app", "openid-new", "15618789180");

        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.phone_country_code = ?") && sql.contains("p.phone = ?")),
                any(RowMapper.class),
                eq("86"),
                eq("15618789180")
        )).thenReturn(targetBefore);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.platform = ?") && sql.contains("p.external_user_id = ?")),
                any(RowMapper.class),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new")
        )).thenAnswer(invocation -> targetIdentityAssigned.get() ? targetAfter : current);
        when(jdbcTemplate.queryForObject(
                argThat(sql -> sql != null && sql.contains("p.member_no = ?") && sql.contains("p.deleted = FALSE")),
                any(RowMapper.class),
                eq("MBR_TARGET")
        )).thenReturn(targetAfter);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(level("L1", "初级会员", 1, 0, "")));
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("app_id = 'MERGED'")),
                eq("MBR_NEW")
        )).thenReturn(1);
        doAnswer(invocation -> {
            targetIdentityAssigned.set(true);
            return 1;
        }).when(jdbcTemplate).update(
                argThat(sql -> sql != null
                        && sql.contains("platform = ?")
                        && sql.contains("phone_country_code = ?")
                        && sql.contains("WHERE member_no = ?")),
                eq("WECHAT"),
                eq("wx-app"),
                eq("openid-new"),
                isNull(),
                isNull(),
                eq("86"),
                eq("15618789180"),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq("MBR_TARGET")
        );
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_legacy_member_bind")),
                eq("MBR_TARGET"),
                eq("15618789180"),
                eq("MBR_TARGET")
        )).thenReturn(1);
        when(jdbcTemplate.update(
                argThat(sql -> sql != null && sql.contains("INSERT INTO crm_member_stat")),
                eq("MBR_TARGET")
        )).thenReturn(1);

        CrmMemberRepository repository = new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
        );
        var result = repository.bindLegacyMember(new CrmLegacyMemberBindRequest(identity, "15618789180"));

        assertThat(result.memberNo()).isEqualTo("MBR_TARGET");
        assertThat(result.legacyMemberNo()).isEqualTo("MBR_TARGET");
        assertThat(result.bound()).isTrue();
        assertThat(result.message()).isEqualTo("绑定成功");
        assertThat(targetIdentityAssigned).isTrue();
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

    private CrmMemberProfileView profile(String memberNo, String appId, String externalUserId, String phone) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:00+08:00");
        return new CrmMemberProfileView(
                memberNo,
                "WECHAT",
                appId,
                externalUserId,
                "微信用户",
                "",
                phone,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "L1",
                "初级会员",
                1,
                "#FFC23D",
                null,
                0,
                null,
                null,
                null,
                0L,
                0,
                0,
                0L,
                "ENABLED",
                now,
                now
        );
    }

    private CrmMemberProfileView profile(
            String memberNo,
            String levelCode,
            String levelName,
            int levelNo,
            long growthValue
    ) {
        return profile(memberNo, levelCode, levelName, levelNo, growthValue, null);
    }

    private CrmMemberProfileView profile(
            String memberNo,
            String levelCode,
            String levelName,
            int levelNo,
            long growthValue,
            String memberSchemeId
    ) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-22T10:20:00+08:00");
        return new CrmMemberProfileView(
                memberNo,
                "WECHAT",
                "wx-hkp-app",
                "openid-level-test",
                "HKP等级测试会员",
                "",
                "13800000000",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                memberSchemeId,
                null,
                levelCode,
                levelName,
                levelNo,
                "#FFC23D",
                null,
                growthValue,
                null,
                null,
                null,
                0L,
                0,
                0,
                0L,
                "ENABLED",
                now,
                now
        );
    }

    private CrmMemberProfileView invokeWithLevelInfo(
            CrmMemberRepository repository,
            CrmMemberProfileView profile
    ) throws Exception {
        Method method = CrmMemberRepository.class.getDeclaredMethod("withLevelInfo", CrmMemberProfileView.class);
        method.setAccessible(true);
        return (CrmMemberProfileView) method.invoke(repository, profile);
    }

    private CrmMemberRepository repositoryWithStandardLevels(JdbcTemplate jdbcTemplate) {
        when(memberLevelMapper.updateLevelIfUnchanged(anyString(), anyString(), anyString(), anyLong(), any()))
                .thenReturn(1);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(jdbcTemplate.query(
                org.mockito.ArgumentMatchers.<String>argThat(sql -> sql != null && sql.contains("FROM crm_member_level_rule")),
                any(RowMapper.class)
        )).thenReturn(List.of(
                level("L1", "初级会员", 1, 0, ""),
                level("L2", "中级会员", 2, 6000, ""),
                level("L3", "高级会员", 3, 30000, "")
        ));
        return new CrmMemberRepository(
                jdbcTemplate,
                redisTemplate,
                JsonMapper.builder().findAndAddModules().build(),
                memberLevelMapper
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
