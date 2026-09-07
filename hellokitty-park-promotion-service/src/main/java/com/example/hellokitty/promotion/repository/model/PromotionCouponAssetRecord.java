package com.example.hellokitty.promotion.repository.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 用户券资产查询结果。
 */
public class PromotionCouponAssetRecord {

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
    private String refundReturnPolicy;
    private String mutualGroupCode;
    private Boolean stackable;
    private Boolean holidayAvailable;
    private OffsetDateTime validStartAt;
    private OffsetDateTime validEndAt;
    private String couponStatus;
    private OffsetDateTime issuedAt;
    private OffsetDateTime lockedAt;
    private OffsetDateTime usedAt;
    private OffsetDateTime expiredAt;
    private String lockOrderNo;
    private String usedOrderNo;
    private String source;
    private String sourceName;
    private String packageNo;
    private String packageId;
    private String packageName;
    private String refundReturnStatus;
    private String usageThresholdText;
    private String applicableScopeText;
    private String claimSourceText;
    private String usageInstructionHtml;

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

    public String getRefundReturnPolicy() {
        return refundReturnPolicy;
    }

    public void setRefundReturnPolicy(String refundReturnPolicy) {
        this.refundReturnPolicy = refundReturnPolicy;
    }

    public String getMutualGroupCode() {
        return mutualGroupCode;
    }

    public void setMutualGroupCode(String mutualGroupCode) {
        this.mutualGroupCode = mutualGroupCode;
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

    public OffsetDateTime getValidStartAt() {
        return validStartAt;
    }

    public void setValidStartAt(OffsetDateTime validStartAt) {
        this.validStartAt = validStartAt;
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

    public OffsetDateTime getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(OffsetDateTime issuedAt) {
        this.issuedAt = issuedAt;
    }

    public OffsetDateTime getLockedAt() {
        return lockedAt;
    }

    public void setLockedAt(OffsetDateTime lockedAt) {
        this.lockedAt = lockedAt;
    }

    public OffsetDateTime getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(OffsetDateTime usedAt) {
        this.usedAt = usedAt;
    }

    public OffsetDateTime getExpiredAt() {
        return expiredAt;
    }

    public void setExpiredAt(OffsetDateTime expiredAt) {
        this.expiredAt = expiredAt;
    }

    public String getLockOrderNo() {
        return lockOrderNo;
    }

    public void setLockOrderNo(String lockOrderNo) {
        this.lockOrderNo = lockOrderNo;
    }

    public String getUsedOrderNo() {
        return usedOrderNo;
    }

    public void setUsedOrderNo(String usedOrderNo) {
        this.usedOrderNo = usedOrderNo;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getSourceName() {
        return sourceName;
    }

    public void setSourceName(String sourceName) {
        this.sourceName = sourceName;
    }

    public String getPackageNo() {
        return packageNo;
    }

    public void setPackageNo(String packageNo) {
        this.packageNo = packageNo;
    }

    public String getPackageId() {
        return packageId;
    }

    public void setPackageId(String packageId) {
        this.packageId = packageId;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getRefundReturnStatus() {
        return refundReturnStatus;
    }

    public void setRefundReturnStatus(String refundReturnStatus) {
        this.refundReturnStatus = refundReturnStatus;
    }

    public String getUsageThresholdText() {
        return usageThresholdText;
    }

    public void setUsageThresholdText(String usageThresholdText) {
        this.usageThresholdText = usageThresholdText;
    }

    public String getApplicableScopeText() {
        return applicableScopeText;
    }

    public void setApplicableScopeText(String applicableScopeText) {
        this.applicableScopeText = applicableScopeText;
    }

    public String getClaimSourceText() {
        return claimSourceText;
    }

    public void setClaimSourceText(String claimSourceText) {
        this.claimSourceText = claimSourceText;
    }

    public String getUsageInstructionHtml() {
        return usageInstructionHtml;
    }

    public void setUsageInstructionHtml(String usageInstructionHtml) {
        this.usageInstructionHtml = usageInstructionHtml;
    }
}
