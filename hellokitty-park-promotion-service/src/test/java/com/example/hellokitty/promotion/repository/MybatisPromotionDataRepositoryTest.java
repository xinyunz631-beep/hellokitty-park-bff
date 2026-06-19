package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.mapper.PromotionActivityMapper;
import com.example.hellokitty.promotion.mapper.PromotionHolidayCalendarMapper;
import com.example.hellokitty.promotion.mapper.PromotionMemberCouponMapper;
import com.example.hellokitty.promotion.repository.model.PromotionCouponAssetRecord;
import org.junit.jupiter.api.Test;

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
}
