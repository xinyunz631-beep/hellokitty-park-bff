package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.mapper.PromotionActivityMapper;
import com.example.hellokitty.promotion.mapper.PromotionHolidayCalendarMapper;
import com.example.hellokitty.promotion.mapper.PromotionMemberCouponMapper;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import com.example.hellokitty.promotion.repository.model.PromotionCouponTemplateRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MybatisPromotionDataRepositoryTest {

    private final PromotionActivityMapper activityMapper = mock(PromotionActivityMapper.class);
    private final PromotionMemberCouponMapper memberCouponMapper = mock(PromotionMemberCouponMapper.class);
    private final PromotionHolidayCalendarMapper holidayCalendarMapper = mock(PromotionHolidayCalendarMapper.class);

    private final MybatisPromotionDataRepository repository = new MybatisPromotionDataRepository(
            activityMapper,
            memberCouponMapper,
            holidayCalendarMapper
    );

    @Test
    void backfillMemberCouponsShouldUpsertMissingCrmCoupons() {
        PromotionCouponAssetRecord coupon = new PromotionCouponAssetRecord();
        coupon.setCouponNo("CP_TEST_001");
        coupon.setTemplateNo("TPL_001");
        coupon.setUserId("USER10001");
        coupon.setSceneType("MALL");
        coupon.setCouponStatus("AVAILABLE");

        when(memberCouponMapper.selectMissingCrmCouponsForUser("USER10001", "MALL")).thenReturn(List.of(coupon));
        when(memberCouponMapper.upsertMemberCouponFromCrm(coupon)).thenReturn(1);

        assertThat(repository.backfillMemberCoupons("USER10001", PromotionSceneType.MALL)).isEqualTo(1);
        verify(memberCouponMapper).selectMissingCrmCouponsForUser("USER10001", "MALL");
        verify(memberCouponMapper).upsertMemberCouponFromCrm(coupon);
    }

    @Test
    void backfillMemberCouponsShouldIgnoreBlankUserId() {
        assertThat(repository.backfillMemberCoupons(" ", PromotionSceneType.MALL)).isZero();
        verifyNoInteractions(memberCouponMapper);
    }

    @Test
    void issueCouponShouldUseRelativeExpiryForAfterClaimTemplate() {
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_AFTER_CLAIM");
        template.setTemplateName("After Claim Coupon");
        template.setSceneType("MALL");
        template.setValidityType("AFTER_CLAIM");
        template.setValidDaysAfterClaim(7);
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));

        when(memberCouponMapper.increaseIssuedStock("TPL_AFTER_CLAIM")).thenReturn(1);
        when(memberCouponMapper.insertMemberCoupon(
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("TPL_AFTER_CLAIM"),
                org.mockito.ArgumentMatchers.eq("USER10001"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("manual"),
                org.mockito.ArgumentMatchers.eq("手工领取")
        )).thenReturn(1);
        when(memberCouponMapper.selectMemberNoByExternalUserId("USER10001")).thenReturn("MBR10001");
        when(memberCouponMapper.insertCrmCouponInstance(
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("MBR10001"),
                org.mockito.ArgumentMatchers.eq("TPL_AFTER_CLAIM"),
                org.mockito.ArgumentMatchers.eq("After Claim Coupon"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("manual"),
                org.mockito.ArgumentMatchers.eq("手工领取"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq("手工领取")
        )).thenReturn(1);

        OffsetDateTime before = OffsetDateTime.now();
        repository.issueCoupon("CP_AFTER_CLAIM_001", template, "USER10001", "manual", "手工领取", null, null, null, null, null);
        OffsetDateTime after = OffsetDateTime.now();

        ArgumentCaptor<OffsetDateTime> issuedAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> expiredAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> crmIssuedAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> crmValidStartAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> crmExpiredAtCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(memberCouponMapper).insertMemberCoupon(
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("TPL_AFTER_CLAIM"),
                org.mockito.ArgumentMatchers.eq("USER10001"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                issuedAtCaptor.capture(),
                expiredAtCaptor.capture(),
                org.mockito.ArgumentMatchers.eq("manual"),
                org.mockito.ArgumentMatchers.eq("手工领取")
        );
        assertThat(issuedAtCaptor.getValue()).isBetween(before, after);
        assertThat(expiredAtCaptor.getValue()).isBetween(before.plusDays(7), after.plusDays(7));
        verify(memberCouponMapper).insertCrmCouponInstance(
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("CP_AFTER_CLAIM_001"),
                org.mockito.ArgumentMatchers.eq("MBR10001"),
                org.mockito.ArgumentMatchers.eq("TPL_AFTER_CLAIM"),
                org.mockito.ArgumentMatchers.eq("After Claim Coupon"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                crmIssuedAtCaptor.capture(),
                crmValidStartAtCaptor.capture(),
                crmExpiredAtCaptor.capture(),
                org.mockito.ArgumentMatchers.eq("manual"),
                org.mockito.ArgumentMatchers.eq("手工领取"),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq("手工领取")
        );
        assertThat(crmIssuedAtCaptor.getValue()).isEqualTo(issuedAtCaptor.getValue());
        assertThat(crmValidStartAtCaptor.getValue()).isEqualTo(issuedAtCaptor.getValue());
        assertThat(crmExpiredAtCaptor.getValue()).isEqualTo(expiredAtCaptor.getValue());
    }

    @Test
    void issueCouponShouldMirrorClaimActivityIntoCrmInstanceAndUpdateClaimedCount() {
        PromotionCouponTemplateRecord template = new PromotionCouponTemplateRecord();
        template.setTemplateNo("TPL_ACTIVITY");
        template.setTemplateName("Activity Coupon");
        template.setSceneType("MALL");
        template.setValidityType("FIXED");
        template.setValidStartAt(OffsetDateTime.parse("2026-06-01T00:00:00+08:00"));
        template.setValidEndAt(OffsetDateTime.parse("2026-12-31T23:59:59+08:00"));

        when(memberCouponMapper.increaseIssuedStock("TPL_ACTIVITY")).thenReturn(1);
        when(memberCouponMapper.insertMemberCoupon(
                org.mockito.ArgumentMatchers.eq("CP_ACTIVITY_001"),
                org.mockito.ArgumentMatchers.eq("TPL_ACTIVITY"),
                org.mockito.ArgumentMatchers.eq("USER10001"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("claimActivity"),
                org.mockito.ArgumentMatchers.eq("618 领券活动")
        )).thenReturn(1);
        when(memberCouponMapper.selectMemberNoByExternalUserId("USER10001")).thenReturn("MBR10001");
        when(memberCouponMapper.insertCrmCouponInstance(
                org.mockito.ArgumentMatchers.eq("CP_ACTIVITY_001"),
                org.mockito.ArgumentMatchers.eq("CP_ACTIVITY_001"),
                org.mockito.ArgumentMatchers.eq("MBR10001"),
                org.mockito.ArgumentMatchers.eq("TPL_ACTIVITY"),
                org.mockito.ArgumentMatchers.eq("Activity Coupon"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("claimActivity"),
                org.mockito.ArgumentMatchers.eq("618 领券活动"),
                org.mockito.ArgumentMatchers.eq("claim_activity_001"),
                org.mockito.ArgumentMatchers.eq("618 领券活动"),
                org.mockito.ArgumentMatchers.eq("gift_activity_001"),
                org.mockito.ArgumentMatchers.eq("batch_activity_001"),
                org.mockito.ArgumentMatchers.eq("batch_activity_001"),
                org.mockito.ArgumentMatchers.eq("领券活动领取")
        )).thenReturn(1);

        repository.issueCoupon(
                "CP_ACTIVITY_001",
                template,
                "USER10001",
                "claimActivity",
                "618 领券活动",
                "claim_activity_001",
                "618 领券活动",
                "gift_activity_001",
                "batch_activity_001",
                "batch_activity_001"
        );

        verify(memberCouponMapper).insertCrmCouponInstance(
                org.mockito.ArgumentMatchers.eq("CP_ACTIVITY_001"),
                org.mockito.ArgumentMatchers.eq("CP_ACTIVITY_001"),
                org.mockito.ArgumentMatchers.eq("MBR10001"),
                org.mockito.ArgumentMatchers.eq("TPL_ACTIVITY"),
                org.mockito.ArgumentMatchers.eq("Activity Coupon"),
                org.mockito.ArgumentMatchers.eq("MALL"),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq("claimActivity"),
                org.mockito.ArgumentMatchers.eq("618 领券活动"),
                org.mockito.ArgumentMatchers.eq("claim_activity_001"),
                org.mockito.ArgumentMatchers.eq("618 领券活动"),
                org.mockito.ArgumentMatchers.eq("gift_activity_001"),
                org.mockito.ArgumentMatchers.eq("batch_activity_001"),
                org.mockito.ArgumentMatchers.eq("batch_activity_001"),
                org.mockito.ArgumentMatchers.eq("领券活动领取")
        );
        verify(memberCouponMapper).increaseClaimActivityClaimedCount("claim_activity_001", 1);
    }

    @Test
    void couponLifecycleShouldMirrorPromotionStateIntoCrmInstance() {
        when(memberCouponMapper.lockCoupon("CP_LIFECYCLE_001", "PROMO_001", "MAL202608070001"))
                .thenReturn(1);
        when(memberCouponMapper.useCoupon("CP_LIFECYCLE_001", "MAL202608070001"))
                .thenReturn(1);
        when(memberCouponMapper.releaseCoupon("CP_LIFECYCLE_002"))
                .thenReturn(1);

        repository.lockCoupon("CP_LIFECYCLE_001", "PROMO_001", "MAL202608070001");
        repository.useCoupon("CP_LIFECYCLE_001", "MAL202608070001");
        repository.releaseCoupon("CP_LIFECYCLE_002");

        verify(memberCouponMapper, org.mockito.Mockito.times(2))
                .syncCrmCouponState("CP_LIFECYCLE_001");
        verify(memberCouponMapper).syncCrmCouponState("CP_LIFECYCLE_002");
        verify(memberCouponMapper).increaseTemplateUsedStockByCouponNo("CP_LIFECYCLE_001");
    }

    @Test
    void refundReturnShouldMirrorReturnedCouponsIntoCrmInstances() {
        List<String> couponNos = List.of("CP_RETURN_001", "CP_RETURN_002");
        when(memberCouponMapper.refundReturnCoupons("USER10001", "MAL202608070002", couponNos))
                .thenReturn(2);

        assertThat(repository.refundReturnCoupons("USER10001", "MAL202608070002", couponNos))
                .isEqualTo(2);

        verify(memberCouponMapper).syncCrmCouponStates(couponNos);
    }
}
