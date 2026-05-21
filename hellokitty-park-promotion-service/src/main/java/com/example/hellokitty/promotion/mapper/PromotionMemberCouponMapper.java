package com.example.hellokitty.promotion.mapper;

import com.example.hellokitty.promotion.repository.model.PromotionCouponRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 用户优惠券 MyBatis 查询和状态更新。
 */
@Mapper
public interface PromotionMemberCouponMapper {

    /**
     * 查询用户可用优惠券。
     */
    List<PromotionCouponRecord> selectAvailableCoupons(
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("orderAmountCent") long orderAmountCent,
            @Param("bizTime") OffsetDateTime bizTime,
            @Param("holidayMode") boolean holidayMode
    );

    /**
     * 锁定优惠券。
     */
    int lockCoupon(
            @Param("couponNo") String couponNo,
            @Param("promotionSnapshotNo") String promotionSnapshotNo,
            @Param("orderNo") String orderNo
    );

    /**
     * 核销优惠券。
     */
    int useCoupon(@Param("couponNo") String couponNo, @Param("orderNo") String orderNo);

    /**
     * 释放优惠券。
     */
    int releaseCoupon(@Param("couponNo") String couponNo);
}
