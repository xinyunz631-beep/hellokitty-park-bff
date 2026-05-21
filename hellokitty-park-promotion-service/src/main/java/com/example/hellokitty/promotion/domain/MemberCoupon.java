package com.example.hellokitty.promotion.domain;

import java.time.OffsetDateTime;

/**
 * Mock 阶段使用的用户优惠券模型。
 */
public class MemberCoupon {

    private final String couponNo;

    private final String templateNo;

    private final String couponName;

    private final String userId;

    private final PromotionSceneType sceneType;

    private final long thresholdAmountCent;

    private final long discountAmountCent;

    private final String mutualGroupCode;

    private final boolean stackable;

    private final boolean holidayAvailable;

    private final OffsetDateTime validEndAt;

    private CouponStatus status;

    public MemberCoupon(
            String couponNo,
            String templateNo,
            String couponName,
            String userId,
            PromotionSceneType sceneType,
            long thresholdAmountCent,
            long discountAmountCent,
            String mutualGroupCode,
            boolean stackable,
            OffsetDateTime validEndAt
    ) {
        this(
                couponNo,
                templateNo,
                couponName,
                userId,
                sceneType,
                thresholdAmountCent,
                discountAmountCent,
                mutualGroupCode,
                stackable,
                true,
                validEndAt,
                CouponStatus.AVAILABLE
        );
    }

    public MemberCoupon(
            String couponNo,
            String templateNo,
            String couponName,
            String userId,
            PromotionSceneType sceneType,
            long thresholdAmountCent,
            long discountAmountCent,
            String mutualGroupCode,
            boolean stackable,
            boolean holidayAvailable,
            OffsetDateTime validEndAt,
            CouponStatus status
    ) {
        this.couponNo = couponNo;
        this.templateNo = templateNo;
        this.couponName = couponName;
        this.userId = userId;
        this.sceneType = sceneType;
        this.thresholdAmountCent = thresholdAmountCent;
        this.discountAmountCent = discountAmountCent;
        this.mutualGroupCode = mutualGroupCode;
        this.stackable = stackable;
        this.holidayAvailable = holidayAvailable;
        this.validEndAt = validEndAt;
        this.status = status;
    }

    public String getCouponNo() {
        return couponNo;
    }

    public String getTemplateNo() {
        return templateNo;
    }

    public String getCouponName() {
        return couponName;
    }

    public String getUserId() {
        return userId;
    }

    public PromotionSceneType getSceneType() {
        return sceneType;
    }

    public long getThresholdAmountCent() {
        return thresholdAmountCent;
    }

    public long getDiscountAmountCent() {
        return discountAmountCent;
    }

    public String getMutualGroupCode() {
        return mutualGroupCode;
    }

    public boolean isStackable() {
        return stackable;
    }

    public boolean isHolidayAvailable() {
        return holidayAvailable;
    }

    public OffsetDateTime getValidEndAt() {
        return validEndAt;
    }

    public CouponStatus getStatus() {
        return status;
    }

    public void setStatus(CouponStatus status) {
        this.status = status;
    }
}
