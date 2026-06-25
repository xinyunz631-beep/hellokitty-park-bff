package com.example.hellokitty.member.service;

import com.example.hellokitty.member.dto.MemberPaymentPaidMessage;
import com.example.hellokitty.member.mapper.MemberGrowthMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MemberGrowthServiceTest {

    @Test
    void postPaymentGrowthShouldCreateIdempotentGrowthRecord() {
        MemberGrowthMapper mapper = mock(MemberGrowthMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        MemberGrowthService service = new MemberGrowthService(mapper, redisTemplate);
        OffsetDateTime paidAt = OffsetDateTime.parse("2026-06-25T23:36:48+08:00");
        when(mapper.findOrderByOrderNo("TKT202606250001")).thenReturn(new MemberGrowthMapper.PaymentOrderRow(
                "TKT202606250001",
                null,
                "wx-app",
                "openid-1",
                "TICKET",
                6020L,
                "PAYING",
                "WECHAT",
                "WECHAT",
                "Kitty",
                null,
                OffsetDateTime.parse("2026-06-25T23:35:00+08:00")
        ));
        when(mapper.lockProfileByIdentity("WECHAT", "wx-app", "openid-1")).thenReturn(new MemberGrowthMapper.MemberProfileRow(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "openid-1",
                "L1",
                null,
                0L,
                10L
        ));
        when(mapper.findMatchingGrowthSchemes(null, "L1", "ticketOrder")).thenReturn(List.of(new MemberGrowthMapper.GrowthSchemeRow(
                "growth_default_trade",
                "默认交易成长值方案",
                "paidAmount",
                null,
                1L,
                true,
                null,
                "never",
                null,
                null
        )));
        when(mapper.insertGrowthRecord(any(MemberGrowthMapper.GrowthRecordInsert.class))).thenReturn(1);

        MemberGrowthService.GrowthPostingResult result = service.postPaymentGrowth(new MemberPaymentPaidMessage(
                "PAY_1",
                "TKT202606250001",
                "WECHAT",
                "4200001",
                6020L,
                paidAt,
                Map.of()
        ));

        assertThat(result.posted()).isTrue();
        assertThat(result.memberNo()).isEqualTo("MBR_1");
        assertThat(result.growthValue()).isEqualTo(60L);
        assertThat(result.pointsValue()).isEqualTo(60L);
        ArgumentCaptor<MemberGrowthMapper.GrowthRecordInsert> recordCaptor =
                ArgumentCaptor.forClass(MemberGrowthMapper.GrowthRecordInsert.class);
        verify(mapper).insertGrowthRecord(recordCaptor.capture());
        assertThat(recordCaptor.getValue().recordId()).isEqualTo("GROWTH_PAY_TKT202606250001");
        assertThat(recordCaptor.getValue().bizType()).isEqualTo("ticketOrder");
        assertThat(recordCaptor.getValue().balanceAfter()).isEqualTo(70L);
        ArgumentCaptor<MemberGrowthMapper.ProfileGrowthChange> changeCaptor =
                ArgumentCaptor.forClass(MemberGrowthMapper.ProfileGrowthChange.class);
        verify(mapper).updateProfileGrowth(changeCaptor.capture());
        assertThat(changeCaptor.getValue().growthDelta()).isEqualTo(60L);
        assertThat(changeCaptor.getValue().pointsDelta()).isEqualTo(60L);
        verify(redisTemplate).delete("hellokitty:crm:member:profile:WECHAT:wx-app:openid-1");
    }

    @Test
    void postPaymentGrowthShouldNotUpdateProfileWhenRecordAlreadyExists() {
        MemberGrowthMapper mapper = mock(MemberGrowthMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        MemberGrowthService service = new MemberGrowthService(mapper, redisTemplate);
        when(mapper.findOrderByOrderNo("MAL202606250001")).thenReturn(new MemberGrowthMapper.PaymentOrderRow(
                "MAL202606250001",
                "WECHAT",
                "wx-app",
                "openid-1",
                "MALL",
                9900L,
                "FULFILLING",
                "WECHAT",
                "WECHAT",
                null,
                OffsetDateTime.parse("2026-06-25T23:36:48+08:00"),
                OffsetDateTime.parse("2026-06-25T23:35:00+08:00")
        ));
        when(mapper.lockProfileByIdentity("WECHAT", "wx-app", "openid-1")).thenReturn(new MemberGrowthMapper.MemberProfileRow(
                "MBR_1",
                "WECHAT",
                "wx-app",
                "openid-1",
                "L1",
                null,
                0L,
                0L
        ));
        when(mapper.findMatchingGrowthSchemes(null, "L1", "mallOrder")).thenReturn(List.of(new MemberGrowthMapper.GrowthSchemeRow(
                "growth_default_trade",
                "默认交易成长值方案",
                "paidAmount",
                null,
                1L,
                true,
                null,
                "never",
                null,
                null
        )));
        when(mapper.insertGrowthRecord(any(MemberGrowthMapper.GrowthRecordInsert.class))).thenReturn(0);

        MemberGrowthService.GrowthPostingResult result = service.postPaymentGrowth(new MemberPaymentPaidMessage(
                "PAY_1",
                "MAL202606250001",
                "WECHAT",
                "4200001",
                9900L,
                OffsetDateTime.parse("2026-06-25T23:36:48+08:00"),
                Map.of()
        ));

        assertThat(result.posted()).isFalse();
        assertThat(result.reason()).isEqualTo("ALREADY_POSTED");
        verify(mapper, never()).updateProfileGrowth(any());
        verify(redisTemplate, never()).delete(any(String.class));
    }

    @Test
    void postPaymentGrowthShouldCreateProfileWhenIdentityIsMissingInCrm() {
        MemberGrowthMapper mapper = mock(MemberGrowthMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        MemberGrowthService service = new MemberGrowthService(mapper, redisTemplate);
        when(mapper.findOrderByOrderNo("HTL202606250001")).thenReturn(new MemberGrowthMapper.PaymentOrderRow(
                "HTL202606250001",
                null,
                "wx-app",
                "openid-1",
                "HOTEL",
                10000L,
                "PAYING",
                "WECHAT",
                "WECHAT",
                null,
                null,
                OffsetDateTime.parse("2026-06-25T23:35:00+08:00")
        ));
        when(mapper.lockProfileByIdentity("WECHAT", "wx-app", "openid-1"))
                .thenReturn(null)
                .thenReturn(new MemberGrowthMapper.MemberProfileRow(
                        "MBR_CREATED",
                        "WECHAT",
                        "wx-app",
                        "openid-1",
                        "L1",
                        null,
                        0L,
                        0L
                ));
        when(mapper.findMatchingGrowthSchemes(null, "L1", "hotelOrder")).thenReturn(List.of(new MemberGrowthMapper.GrowthSchemeRow(
                "growth_default_trade",
                "默认交易成长值方案",
                "paidAmount",
                null,
                1L,
                true,
                null,
                "never",
                null,
                null
        )));
        when(mapper.insertGrowthRecord(any(MemberGrowthMapper.GrowthRecordInsert.class))).thenReturn(1);

        MemberGrowthService.GrowthPostingResult result = service.postPaymentGrowth(new MemberPaymentPaidMessage(
                "PAY_1",
                "HTL202606250001",
                "WECHAT",
                "4200001",
                10000L,
                OffsetDateTime.parse("2026-06-25T23:36:48+08:00"),
                Map.of()
        ));

        assertThat(result.posted()).isTrue();
        assertThat(result.memberNo()).isEqualTo("MBR_CREATED");
        verify(mapper).insertProfileIfAbsent(any(String.class), eq("WECHAT"), eq("wx-app"), eq("openid-1"));
        verify(mapper).insertMemberStatIfAbsent("MBR_CREATED");
    }

    @Test
    void postPaymentGrowthShouldSkipNonProductionOrderNo() {
        MemberGrowthMapper mapper = mock(MemberGrowthMapper.class);
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        MemberGrowthService service = new MemberGrowthService(mapper, redisTemplate);

        MemberGrowthService.GrowthPostingResult result = service.postPaymentGrowth(new MemberPaymentPaidMessage(
                "PAY_1",
                "TK-UAT-MOCK-20260609-001",
                "WECHAT",
                "4200001",
                37800L,
                OffsetDateTime.parse("2026-06-25T23:36:48+08:00"),
                Map.of()
        ));

        assertThat(result.posted()).isFalse();
        assertThat(result.reason()).isEqualTo("ORDER_NO_UNSUPPORTED");
        verify(mapper, never()).findOrderByOrderNo(any(String.class));
    }
}
