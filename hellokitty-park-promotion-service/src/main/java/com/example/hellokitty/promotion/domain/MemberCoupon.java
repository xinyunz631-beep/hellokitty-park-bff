package com.example.hellokitty.promotion.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Mock 阶段使用的用户优惠券模型。
 */
public class MemberCoupon {

    private final String couponNo;

    private final String templateNo;

    private final String couponName;

    private final String userId;

    private final PromotionSceneType sceneType;

    private final String couponType;

    private final long thresholdAmountCent;

    private final long discountAmountCent;

    private final BigDecimal discountPercent;

    private final Long maxDiscountCent;

    private final String mutualGroupCode;

    private final String targetScope;

    private final List<String> targetIds;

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
                "",
                thresholdAmountCent,
                discountAmountCent,
                mutualGroupCode,
                "",
                List.of(),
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
            String couponType,
            long thresholdAmountCent,
            long discountAmountCent,
            String mutualGroupCode,
            String targetScope,
            List<String> targetIds,
            boolean stackable,
            boolean holidayAvailable,
            OffsetDateTime validEndAt,
            CouponStatus status
    ) {
        this(
                couponNo,
                templateNo,
                couponName,
                userId,
                sceneType,
                couponType,
                thresholdAmountCent,
                discountAmountCent,
                null,
                null,
                mutualGroupCode,
                targetScope,
                targetIds,
                stackable,
                holidayAvailable,
                validEndAt,
                status
        );
    }

    public MemberCoupon(
            String couponNo,
            String templateNo,
            String couponName,
            String userId,
            PromotionSceneType sceneType,
            String couponType,
            long thresholdAmountCent,
            long discountAmountCent,
            BigDecimal discountPercent,
            Long maxDiscountCent,
            String mutualGroupCode,
            String targetScope,
            List<String> targetIds,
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
        this.couponType = couponType;
        this.thresholdAmountCent = thresholdAmountCent;
        this.discountAmountCent = discountAmountCent;
        this.discountPercent = discountPercent;
        this.maxDiscountCent = maxDiscountCent;
        this.mutualGroupCode = mutualGroupCode;
        this.targetScope = targetScope;
        this.targetIds = targetIds == null ? List.of() : List.copyOf(targetIds);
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

    public String getCouponType() {
        return couponType;
    }

    public long getThresholdAmountCent() {
        return thresholdAmountCent;
    }

    public long getDiscountAmountCent() {
        return discountAmountCent;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public Long getMaxDiscountCent() {
        return maxDiscountCent;
    }

    public String getMutualGroupCode() {
        return mutualGroupCode;
    }

    public String getTargetScope() {
        return targetScope;
    }

    public List<String> getTargetIds() {
        return targetIds;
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
