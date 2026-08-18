package com.example.hellokitty.promotion.repository.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 用户优惠券查询结果。
 */
public class PromotionCouponRecord {

    private String couponNo;
    private String templateNo;
    private String couponName;
    private String userId;
    private String sceneType;
    private String couponType;
    private Long thresholdAmountCent;
    private Long discountAmountCent;
    private BigDecimal discountPercent;
    private Long maxDiscountCent;
    private String mutualGroupCode;
    private String targetScope;
    private String targetIdsJson;
    private Boolean stackable;
    private Boolean holidayAvailable;
    private OffsetDateTime validEndAt;
    private String couponStatus;

    public String getCouponNo() {
        return couponNo;
    }

    public void setCouponNo(String couponNo) {
        this.couponNo = couponNo;
    }

    public String getTemplateNo() {
        return templateNo;
    }

    public void setTemplateNo(String templateNo) {
        this.templateNo = templateNo;
    }

    public String getCouponName() {
        return couponName;
    }

    public void setCouponName(String couponName) {
        this.couponName = couponName;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSceneType() {
        return sceneType;
    }

    public void setSceneType(String sceneType) {
        this.sceneType = sceneType;
    }

    public String getCouponType() {
        return couponType;
    }

    public void setCouponType(String couponType) {
        this.couponType = couponType;
    }

    public Long getThresholdAmountCent() {
        return thresholdAmountCent;
    }

    public void setThresholdAmountCent(Long thresholdAmountCent) {
        this.thresholdAmountCent = thresholdAmountCent;
    }

    public Long getDiscountAmountCent() {
        return discountAmountCent;
    }

    public void setDiscountAmountCent(Long discountAmountCent) {
        this.discountAmountCent = discountAmountCent;
    }

    public BigDecimal getDiscountPercent() {
        return discountPercent;
    }

    public void setDiscountPercent(BigDecimal discountPercent) {
        this.discountPercent = discountPercent;
    }

    public Long getMaxDiscountCent() {
        return maxDiscountCent;
    }

    public void setMaxDiscountCent(Long maxDiscountCent) {
        this.maxDiscountCent = maxDiscountCent;
    }

    public String getMutualGroupCode() {
        return mutualGroupCode;
    }

    public void setMutualGroupCode(String mutualGroupCode) {
        this.mutualGroupCode = mutualGroupCode;
    }

    public String getTargetScope() {
        return targetScope;
    }

    public void setTargetScope(String targetScope) {
        this.targetScope = targetScope;
    }

    public String getTargetIdsJson() {
        return targetIdsJson;
    }

    public void setTargetIdsJson(String targetIdsJson) {
        this.targetIdsJson = targetIdsJson;
    }

    public Boolean getStackable() {
        return stackable;
    }

    public void setStackable(Boolean stackable) {
        this.stackable = stackable;
    }

    public Boolean getHolidayAvailable() {
        return holidayAvailable;
    }

    public void setHolidayAvailable(Boolean holidayAvailable) {
        this.holidayAvailable = holidayAvailable;
    }

    public OffsetDateTime getValidEndAt() {
        return validEndAt;
    }

    public void setValidEndAt(OffsetDateTime validEndAt) {
        this.validEndAt = validEndAt;
    }

    public String getCouponStatus() {
        return couponStatus;
    }

    public void setCouponStatus(String couponStatus) {
        this.couponStatus = couponStatus;
    }
}
