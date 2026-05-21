package com.example.hellokitty.promotion.repository;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import com.example.hellokitty.promotion.service.PromotionMockData;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 本地 mock 数据仓库，用于没有数据库时跑通促销链路和单元测试。
 */
@Repository
@ConditionalOnProperty(prefix = "promotion", name = "mock-enabled", havingValue = "true", matchIfMissing = true)
public class MockPromotionDataRepository implements PromotionDataRepository {

    private final PromotionMockData mockData;

    public MockPromotionDataRepository(PromotionMockData mockData) {
        this.mockData = mockData;
    }

    @Override
    public List<PromotionActivity> findActivities(PromotionSceneType sceneType, OffsetDateTime bizTime, boolean holidayMode) {
        return mockData.findActivities(sceneType).stream()
                .filter(activity -> !holidayMode || activity.holidayAvailable())
                .toList();
    }

    @Override
    public List<MemberCoupon> findCoupons(
            String userId,
            PromotionSceneType sceneType,
            long orderAmountCent,
            OffsetDateTime bizTime,
            boolean holidayMode
    ) {
        return mockData.findCoupons(userId, sceneType).stream()
                .filter(coupon -> coupon.getStatus() == CouponStatus.AVAILABLE)
                .filter(coupon -> coupon.getThresholdAmountCent() <= orderAmountCent)
                .filter(coupon -> !holidayMode || coupon.isHolidayAvailable())
                .toList();
    }

    @Override
    public Optional<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate) {
        return mockData.findHoliday(sceneType, holidayDate).stream()
                .max(Comparator.comparingLong(PromotionHolidayInfo::syncVersion));
    }

    @Override
    public void lockCoupon(String couponNo, String promotionSnapshotNo, String orderNo) {
        mockData.lockCoupon(couponNo);
    }

    @Override
    public void useCoupon(String couponNo, String orderNo) {
        mockData.useCoupon(couponNo);
    }

    @Override
    public void releaseCoupon(String couponNo) {
        mockData.releaseCoupon(couponNo);
    }
}
