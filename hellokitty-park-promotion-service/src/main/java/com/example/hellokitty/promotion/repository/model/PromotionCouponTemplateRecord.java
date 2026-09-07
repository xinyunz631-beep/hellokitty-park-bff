package com.example.hellokitty.promotion.repository.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 可领取券模板查询结果。
 */
public class PromotionCouponTemplateRecord {

    private String templateNo;
    private String templateName;
    private String sceneType;
    private String couponType;
    private Long thresholdAmountCent;
    private Long discountAmountCent;
    private BigDecimal discountPercent;
    private Long maxDiscountCent;
    private String validityType;
    private Integer validDaysAfterClaim;
    private String targetScope;
    private String refundReturnPolicy;
    private String mutualGroupCode;
    private Boolean stackable;
    private Boolean holidayAvailable;
    private OffsetDateTime issueStartAt;
    private OffsetDateTime issueEndAt;
    private OffsetDateTime validStartAt;
    private OffsetDateTime validEndAt;
    private Integer totalStock;
    private Integer issuedStock;
    private Integer perUserLimit;
    private Long claimedCount;

    public String getTemplateNo() {
        return templateNo;
    }

    public void setTemplateNo(String templateNo) {
        this.templateNo = templateNo;
    }

    public String getTemplateName() {
        return templateName;
    }

    public void setTemplateName(String templateName) {
        this.templateName = templateName;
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

    public String getValidityType() {
        return validityType;
    }

    public void setValidityType(String validityType) {
        this.validityType = validityType;
    }

    public Integer getValidDaysAfterClaim() {
        return validDaysAfterClaim;
    }

    public void setValidDaysAfterClaim(Integer validDaysAfterClaim) {
        this.validDaysAfterClaim = validDaysAfterClaim;
    }

    public String getTargetScope() {
        return targetScope;
    }

    public void setTargetScope(String targetScope) {
        this.targetScope = targetScope;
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

    public OffsetDateTime getIssueStartAt() {
        return issueStartAt;
    }

    public void setIssueStartAt(OffsetDateTime issueStartAt) {
        this.issueStartAt = issueStartAt;
    }

    public OffsetDateTime getIssueEndAt() {
        return issueEndAt;
    }

    public void setIssueEndAt(OffsetDateTime issueEndAt) {
        this.issueEndAt = issueEndAt;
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

    public Integer getTotalStock() {
        return totalStock;
    }

    public void setTotalStock(Integer totalStock) {
        this.totalStock = totalStock;
    }

    public Integer getIssuedStock() {
        return issuedStock;
    }

    public void setIssuedStock(Integer issuedStock) {
        this.issuedStock = issuedStock;
    }

    public Integer getPerUserLimit() {
        return perUserLimit;
    }

    public void setPerUserLimit(Integer perUserLimit) {
        this.perUserLimit = perUserLimit;
    }

    public Long getClaimedCount() {
        return claimedCount;
    }

    public void setClaimedCount(Long claimedCount) {
        this.claimedCount = claimedCount;
    }

    private String usageThresholdText;
    private String applicableScopeText;
    private String claimSourceText;
    private String usageInstructionHtml;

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
