package com.example.hellokitty.xxljob.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * 深大商城/酒店库存同步配置。
 */
@ConfigurationProperties(prefix = "shenda.inventory-sync")
public class ShendaMallInventorySyncProperties {

    private String thirdpartyBaseUrl = "http://127.0.0.1:8089";

    private String mallMethodName = "getStorageCountInfo";

    private String hotelMethodName = "disabled";

    private String storageCode = "";

    private String locationCode = "";

    private int goodsCodeLimit = 500;

    private boolean h5SalesSyncEnabled = false;

    private LocalDate h5SalesSyncStopDate = LocalDate.parse("2026-07-15");

    private String h5MallBaseUrl = "https://dms.hellokittypark.cn";

    private String h5MallProductStoreId = "OnlineStore";

    private String h5MallProdCatalogId = "RetailCatalog";

    private int h5MallPageSize = 100;

    private List<String> mallGoodsTypeCodes = List.of("10702");

    private List<String> diningGoodsTypeCodes = List.of();

    private List<String> mallLocationCodes = List.of("001", "001045");

    private List<String> diningLocationCodes = List.of("002");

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

    public String getStorageCode() {
        return storageCode;
    }

    public void setStorageCode(String storageCode) {
        this.storageCode = storageCode;
    }

    public String getLocationCode() {
        return locationCode;
    }

    public void setLocationCode(String locationCode) {
        this.locationCode = locationCode;
    }

    public int getGoodsCodeLimit() {
        return goodsCodeLimit;
    }

    public void setGoodsCodeLimit(int goodsCodeLimit) {
        this.goodsCodeLimit = goodsCodeLimit;
    }

    public boolean isH5SalesSyncEnabled() {
        return h5SalesSyncEnabled;
    }

    public void setH5SalesSyncEnabled(boolean h5SalesSyncEnabled) {
        this.h5SalesSyncEnabled = h5SalesSyncEnabled;
    }

    public LocalDate getH5SalesSyncStopDate() {
        return h5SalesSyncStopDate;
    }

    public void setH5SalesSyncStopDate(LocalDate h5SalesSyncStopDate) {
        this.h5SalesSyncStopDate = h5SalesSyncStopDate;
    }

    public String getH5MallBaseUrl() {
        return h5MallBaseUrl;
    }

    public void setH5MallBaseUrl(String h5MallBaseUrl) {
        this.h5MallBaseUrl = h5MallBaseUrl;
    }

    public String getH5MallProductStoreId() {
        return h5MallProductStoreId;
    }

    public void setH5MallProductStoreId(String h5MallProductStoreId) {
        this.h5MallProductStoreId = h5MallProductStoreId;
    }

    public String getH5MallProdCatalogId() {
        return h5MallProdCatalogId;
    }

    public void setH5MallProdCatalogId(String h5MallProdCatalogId) {
        this.h5MallProdCatalogId = h5MallProdCatalogId;
    }

    public int getH5MallPageSize() {
        return h5MallPageSize;
    }

    public void setH5MallPageSize(int h5MallPageSize) {
        this.h5MallPageSize = h5MallPageSize;
    }

    public List<String> getMallGoodsTypeCodes() {
        return mallGoodsTypeCodes;
    }

    public void setMallGoodsTypeCodes(List<String> mallGoodsTypeCodes) {
        this.mallGoodsTypeCodes = mallGoodsTypeCodes;
    }

    public List<String> getDiningGoodsTypeCodes() {
        return diningGoodsTypeCodes;
    }

    public void setDiningGoodsTypeCodes(List<String> diningGoodsTypeCodes) {
        this.diningGoodsTypeCodes = diningGoodsTypeCodes;
    }

    public List<String> getMallLocationCodes() {
        return mallLocationCodes;
    }

    public void setMallLocationCodes(List<String> mallLocationCodes) {
        this.mallLocationCodes = mallLocationCodes;
    }

    public List<String> getDiningLocationCodes() {
        return diningLocationCodes;
    }

    public void setDiningLocationCodes(List<String> diningLocationCodes) {
        this.diningLocationCodes = diningLocationCodes;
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
