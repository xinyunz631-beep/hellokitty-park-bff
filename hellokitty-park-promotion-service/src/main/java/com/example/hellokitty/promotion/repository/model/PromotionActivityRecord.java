package com.example.hellokitty.promotion.repository.model;

import java.math.BigDecimal;

/**
 * promotion_activity 查询结果。
 */
public class PromotionActivityRecord {

    private String activityNo;
    private String sceneType;
    private String activityName;
    private String discountType;
    private String targetScope;
    private String targetId;
    private Long thresholdAmountCent;
    private Long discountAmountCent;
    private BigDecimal discountPercent;
    private Long maxDiscountCent;
    private String mutualGroupCode;
    private Boolean holidayAvailable;
    private Boolean stackable;
    private Boolean itemOccupy;
    private Integer priority;

    public String getActivityNo() {
        return activityNo;
    }

    public void setActivityNo(String activityNo) {
        this.activityNo = activityNo;
    }

    public String getSceneType() {
        return sceneType;
    }

    public void setSceneType(String sceneType) {
        this.sceneType = sceneType;
    }

    public String getActivityName() {
        return activityName;
    }

    public void setActivityName(String activityName) {
        this.activityName = activityName;
    }

    public String getDiscountType() {
        return discountType;
    }

    public void setDiscountType(String discountType) {
        this.discountType = discountType;
    }

    public String getTargetScope() {
        return targetScope;
    }

    public void setTargetScope(String targetScope) {
        this.targetScope = targetScope;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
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

    public Boolean getHolidayAvailable() {
        return holidayAvailable;
    }

    public void setHolidayAvailable(Boolean holidayAvailable) {
        this.holidayAvailable = holidayAvailable;
    }

    public Boolean getStackable() {
        return stackable;
    }

    public void setStackable(Boolean stackable) {
        this.stackable = stackable;
    }

    public Boolean getItemOccupy() {
        return itemOccupy;
    }

    public void setItemOccupy(Boolean itemOccupy) {
        this.itemOccupy = itemOccupy;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }
}
