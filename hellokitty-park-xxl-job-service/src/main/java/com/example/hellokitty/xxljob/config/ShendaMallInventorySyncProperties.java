package com.example.hellokitty.xxljob.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 深大商城/酒店库存同步配置。
 */
@ConfigurationProperties(prefix = "shenda.inventory-sync")
public class ShendaMallInventorySyncProperties {

    private String thirdpartyBaseUrl = "http://127.0.0.1:8089";

    private String mallMethodName = "MALL_GOODS_STOCK_QUERY";

    private String hotelMethodName = "HOTEL_ROOM_STOCK_QUERY";

    private Duration connectTimeout = Duration.ofSeconds(3);

    private Duration readTimeout = Duration.ofSeconds(30);

    public String getThirdpartyBaseUrl() {
        return thirdpartyBaseUrl;
    }

    public void setThirdpartyBaseUrl(String thirdpartyBaseUrl) {
        this.thirdpartyBaseUrl = thirdpartyBaseUrl;
    }

    public String getMallMethodName() {
        return mallMethodName;
    }

    public void setMallMethodName(String mallMethodName) {
        this.mallMethodName = mallMethodName;
    }

    public String getHotelMethodName() {
        return hotelMethodName;
    }

    public void setHotelMethodName(String hotelMethodName) {
        this.hotelMethodName = hotelMethodName;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }
}
