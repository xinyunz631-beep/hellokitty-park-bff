package com.example.hellokitty.promotion.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.MemberCoupon;
import com.example.hellokitty.promotion.domain.PromotionActivity;
import com.example.hellokitty.promotion.domain.PromotionHolidayInfo;
import com.example.hellokitty.promotion.domain.PromotionSceneType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 单元测试用促销种子数据，生产环境使用 {@link com.example.hellokitty.promotion.repository.MybatisPromotionDataRepository}。
 */
public class PromotionMockData {

    private final List<PromotionActivity> activities = new ArrayList<>();

    private final Map<String, MemberCoupon> coupons = new LinkedHashMap<>();

    private final List<PromotionHolidayInfo> holidays = new ArrayList<>();

    public PromotionMockData() {
        reset();
    }

    /**
     * 重置 mock 数据，单元测试中用于隔离券状态。
     */
    public final void reset() {
        activities.clear();
        coupons.clear();
        holidays.clear();

        activities.add(new PromotionActivity(
                "ACT_TICKET_EARLY_BIRD",
                PromotionSceneType.TICKET,
                "门票早鸟九折",
                "ITEM_PERCENT",
                "ITEM_TYPE",
                "TICKET",
                0,
                0,
                90,
                8000,
                "TICKET_PRICE",
                true,
                true,
                true,
                100
        ));
        activities.add(new PromotionActivity(
                "ACT_TICKET_FAMILY_PACKAGE",
                PromotionSceneType.TICKET,
                "亲子套票立减30元",
                "PACKAGE_AMOUNT",
                "CATEGORY_PAIR",
                "ADULT_TICKET+CHILD_TICKET",
                0,
                3000,
                0,
                3000,
                "TICKET_PACKAGE",
                true,
                true,
                true,
                90
        ));
        activities.add(new PromotionActivity(
                "ACT_MALL_ORDER_200_30",
                PromotionSceneType.MALL,
                "乐园商城满200减30",
                "ORDER_THRESHOLD_AMOUNT",
                "ORDER",
                "",
                20000,
                3000,
                0,
                3000,
                "MALL_ORDER",
                true,
                true,
                false,
                80
        ));
        activities.add(new PromotionActivity(
                "ACT_MALL_FREE_FREIGHT",
                PromotionSceneType.MALL,
                "乐园商城满200包邮",
                "FREIGHT_REDUCTION",
                "FREIGHT",
                "",
                20000,
                0,
                0,
                0,
                "FREIGHT",
                true,
                true,
                false,
                70
        ));
        activities.add(new PromotionActivity(
                "ACT_MALL_MEMBER_L1_98",
                PromotionSceneType.MALL,
                "初级会员购物9.8折",
                "ORDER_PERCENT",
                "ORDER",
                "",
                0,
                0,
                98,
                0,
                "MALL_MEMBER",
                true,
                true,
                false,
                75
        ));
        activities.add(new PromotionActivity(
                "ACT_MALL_MEMBER_L2_92",
                PromotionSceneType.MALL,
                "中级会员购物9.2折",
                "ORDER_PERCENT",
                "ORDER",
                "",
                0,
                0,
                92,
                0,
                "MALL_MEMBER",
                true,
                true,
                false,
                75
        ));
        activities.add(new PromotionActivity(
                "ACT_MALL_MEMBER_L3_88",
                PromotionSceneType.MALL,
                "高级会员购物8.8折",
                "ORDER_PERCENT",
                "ORDER",
                "",
                0,
                0,
                88,
                0,
                "MALL_MEMBER",
                true,
                true,
                false,
                75
        ));
        activities.add(new PromotionActivity(
                "ACT_DINING_MAIN_5_OFF",
                PromotionSceneType.DINING,
                "主食每份立减5元",
                "ITEM_AMOUNT",
                "CATEGORY",
                "MAIN",
                0,
                500,
                0,
                0,
                "DINING_ITEM",
                true,
                true,
                true,
                100
        ));
        activities.add(new PromotionActivity(
                "ACT_DINING_AB_10_OFF",
                PromotionSceneType.DINING,
                "主食加饮品立减10元",
                "PACKAGE_AMOUNT",
                "CATEGORY_PAIR",
                "MAIN+DRINK",
                0,
                1000,
                0,
                1000,
                "DINING_PACKAGE",
                true,
                true,
                true,
                90
        ));
        activities.add(new PromotionActivity(
                "ACT_DINING_ORDER_100_10",
                PromotionSceneType.DINING,
                "餐饮满100减10",
                "ORDER_THRESHOLD_AMOUNT",
                "ORDER",
                "",
                10000,
                1000,
                0,
                1000,
                "DINING_ORDER",
                true,
                true,
                false,
                80
        ));
        activities.add(new PromotionActivity(
                "ACT_DINING_FREE_DELIVERY",
                PromotionSceneType.DINING,
                "餐饮配送费减免",
                "FREIGHT_REDUCTION",
                "FREIGHT",
                "",
                0,
                0,
                0,
                0,
                "FREIGHT",
                true,
                true,
                false,
                70
        ));

        OffsetDateTime validEndAt = OffsetDateTime.now().plusDays(30);
        putCoupon(new MemberCoupon(
                "CP_TICKET_BIRTHDAY_50",
                "TPL_TICKET_BIRTHDAY_50",
                "门票生日券50元",
                "USER10001",
                PromotionSceneType.TICKET,
                10000,
                5000,
                "COUPON_TICKET",
                true,
                validEndAt
        ));
        putCoupon(new MemberCoupon(
                "CP_MALL_PLATFORM_20",
                "TPL_MALL_PLATFORM_20",
                "商城平台券20元",
                "USER10001",
                PromotionSceneType.MALL,
                10000,
                2000,
                "COUPON_PLATFORM",
                true,
                validEndAt
        ));
        putCoupon(new MemberCoupon(
                "CP_DINING_10",
                "TPL_DINING_10",
                "餐饮券10元",
                "USER10001",
                PromotionSceneType.DINING,
                5000,
                1000,
                "COUPON_DINING",
                true,
                validEndAt
        ));

        holidays.add(new PromotionHolidayInfo(
                PromotionSceneType.TICKET,
                LocalDate.of(2026, 5, 1),
                "劳动节门票促销日",
                "LEGAL_HOLIDAY",
                true,
                1
        ));
        holidays.add(new PromotionHolidayInfo(
                PromotionSceneType.MALL,
                LocalDate.of(2026, 5, 1),
                "劳动节商城促销日",
                "LEGAL_HOLIDAY",
                true,
                1
        ));
        holidays.add(new PromotionHolidayInfo(
                PromotionSceneType.DINING,
                LocalDate.of(2026, 5, 5),
                "园区餐饮促销黑名单日",
                "BLACKOUT_DAY",
                false,
                1
        ));
    }

    public List<PromotionActivity> findActivities(PromotionSceneType sceneType) {
        return activities.stream()
                .filter(activity -> activity.sceneType() == sceneType)
                .sorted(Comparator.comparingInt(PromotionActivity::priority).reversed())
                .toList();
    }

    public List<MemberCoupon> findCoupons(String userId, PromotionSceneType sceneType) {
        return coupons.values().stream()
                .filter(coupon -> coupon.getUserId().equals(userId))
                .filter(coupon -> coupon.getSceneType() == sceneType)
                .sorted(Comparator.comparing(MemberCoupon::getValidEndAt))
                .toList();
    }

    public List<MemberCoupon> findAllCoupons(String userId) {
        return coupons.values().stream()
                .filter(coupon -> coupon.getUserId().equals(userId))
                .sorted(Comparator.comparing(MemberCoupon::getValidEndAt))
                .toList();
    }

    public List<PromotionHolidayInfo> findHoliday(PromotionSceneType sceneType, LocalDate holidayDate) {
        return holidays.stream()
                .filter(holiday -> holiday.holidayDate().equals(holidayDate))
                .filter(holiday -> holiday.sceneType() == sceneType)
                .toList();
    }

    public MemberCoupon getCoupon(String couponNo) {
        MemberCoupon coupon = coupons.get(couponNo);
        if (coupon == null) {
            throw new BizException("PROMOTION_COUPON_NOT_FOUND", "优惠券不存在");
        }
        return coupon;
    }

    public void lockCoupon(String couponNo) {
        MemberCoupon coupon = getCoupon(couponNo);
        if (coupon.getStatus() != CouponStatus.AVAILABLE) {
            throw new BizException("PROMOTION_COUPON_NOT_AVAILABLE", "优惠券不可用");
        }
        coupon.setStatus(CouponStatus.LOCKED);
    }

    public void useCoupon(String couponNo) {
        MemberCoupon coupon = getCoupon(couponNo);
        if (coupon.getStatus() != CouponStatus.LOCKED) {
            throw new BizException("PROMOTION_COUPON_NOT_LOCKED", "优惠券未锁定，不能核销");
        }
        coupon.setStatus(CouponStatus.USED);
    }

    public void releaseCoupon(String couponNo) {
        MemberCoupon coupon = getCoupon(couponNo);
        if (coupon.getStatus() == CouponStatus.LOCKED) {
            coupon.setStatus(CouponStatus.AVAILABLE);
        }
    }

    public int refundReturnCoupons(String userId) {
        int count = 0;
        for (MemberCoupon coupon : coupons.values()) {
            if (coupon.getUserId().equals(userId) && coupon.getStatus() == CouponStatus.USED) {
                coupon.setStatus(CouponStatus.AVAILABLE);
                count++;
            }
        }
        return count;
    }

    private void putCoupon(MemberCoupon coupon) {
        coupons.put(coupon.getCouponNo(), coupon);
    }
}
