package com.example.hellokitty.xxljob.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 节假日同步任务配置。
 */
@ConfigurationProperties(prefix = "holiday.sync")
public class HolidaySyncProperties {

    /**
     * 远程节假日接口，{year} 会被替换为年份。
     */
    private String providerUrl = "https://timor.tech/api/holiday/year/{year}";

    /**
     * 默认同步当前年。
     */
    private boolean syncCurrentYear = true;

    /**
     * 默认同步下一年，避免跨年预售门票查不到节假日。
     */
    private boolean syncNextYear = true;

    /**
     * 是否补齐普通周末。
     */
    private boolean includeWeekend = true;

    /**
     * 法定节假日默认是否允许促销。
     */
    private boolean holidayPromotionAvailable = true;

    /**
     * 周末默认是否允许促销。
     */
    private boolean weekendPromotionAvailable = true;

    /**
     * 调休工作日默认是否允许促销。
     */
    private boolean makeupWorkdayPromotionAvailable = true;

    /**
     * HTTP 连接超时。
     */
    private Duration connectTimeout = Duration.ofSeconds(5);

    /**
     * HTTP 请求超时。
     */
    private Duration requestTimeout = Duration.ofSeconds(15);

    public String getProviderUrl() {
        return providerUrl;
    }

    public void setProviderUrl(String providerUrl) {
        this.providerUrl = providerUrl;
    }

    public boolean isSyncCurrentYear() {
        return syncCurrentYear;
    }

    public void setSyncCurrentYear(boolean syncCurrentYear) {
        this.syncCurrentYear = syncCurrentYear;
    }

    public boolean isSyncNextYear() {
        return syncNextYear;
    }

    public void setSyncNextYear(boolean syncNextYear) {
        this.syncNextYear = syncNextYear;
    }

    public boolean isIncludeWeekend() {
        return includeWeekend;
    }

    public void setIncludeWeekend(boolean includeWeekend) {
        this.includeWeekend = includeWeekend;
    }

    public boolean isHolidayPromotionAvailable() {
        return holidayPromotionAvailable;
    }

    public void setHolidayPromotionAvailable(boolean holidayPromotionAvailable) {
        this.holidayPromotionAvailable = holidayPromotionAvailable;
    }

    public boolean isWeekendPromotionAvailable() {
        return weekendPromotionAvailable;
    }

    public void setWeekendPromotionAvailable(boolean weekendPromotionAvailable) {
        this.weekendPromotionAvailable = weekendPromotionAvailable;
    }

    public boolean isMakeupWorkdayPromotionAvailable() {
        return makeupWorkdayPromotionAvailable;
    }

    public void setMakeupWorkdayPromotionAvailable(boolean makeupWorkdayPromotionAvailable) {
        this.makeupWorkdayPromotionAvailable = makeupWorkdayPromotionAvailable;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }
}
