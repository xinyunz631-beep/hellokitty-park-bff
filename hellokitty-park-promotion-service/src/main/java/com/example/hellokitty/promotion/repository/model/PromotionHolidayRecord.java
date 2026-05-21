package com.example.hellokitty.promotion.repository.model;

import java.time.LocalDate;

/**
 * promotion_holiday_calendar 查询结果。
 */
public class PromotionHolidayRecord {

    private String sceneType;
    private LocalDate holidayDate;
    private String holidayName;
    private String holidayType;
    private Boolean promotionAvailable;
    private Long syncVersion;

    public String getSceneType() {
        return sceneType;
    }

    public void setSceneType(String sceneType) {
        this.sceneType = sceneType;
    }

    public LocalDate getHolidayDate() {
        return holidayDate;
    }

    public void setHolidayDate(LocalDate holidayDate) {
        this.holidayDate = holidayDate;
    }

    public String getHolidayName() {
        return holidayName;
    }

    public void setHolidayName(String holidayName) {
        this.holidayName = holidayName;
    }

    public String getHolidayType() {
        return holidayType;
    }

    public void setHolidayType(String holidayType) {
        this.holidayType = holidayType;
    }

    public Boolean getPromotionAvailable() {
        return promotionAvailable;
    }

    public void setPromotionAvailable(Boolean promotionAvailable) {
        this.promotionAvailable = promotionAvailable;
    }

    public Long getSyncVersion() {
        return syncVersion;
    }

    public void setSyncVersion(Long syncVersion) {
        this.syncVersion = syncVersion;
    }
}
