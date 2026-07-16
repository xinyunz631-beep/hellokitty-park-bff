package com.example.hellokitty.xxljob.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 门票和酒店库存每日补足配置。
 */
@ConfigurationProperties(prefix = "inventory.replenishment")
public class InventoryReplenishmentProperties {

    private int targetStock = 99999;

    private int ticketWindowDays = 180;

    private int hotelWindowDays = 60;

    private long hotelPriceCent = 100000L;

    private String operator = "xxl-job-inventory-replenishment";

    public int getTargetStock() {
        return targetStock;
    }

    public void setTargetStock(int targetStock) {
        this.targetStock = targetStock;
    }

    public int getTicketWindowDays() {
        return ticketWindowDays;
    }

    public void setTicketWindowDays(int ticketWindowDays) {
        this.ticketWindowDays = ticketWindowDays;
    }

    public int getHotelWindowDays() {
        return hotelWindowDays;
    }

    public void setHotelWindowDays(int hotelWindowDays) {
        this.hotelWindowDays = hotelWindowDays;
    }

    public long getHotelPriceCent() {
        return hotelPriceCent;
    }

    public void setHotelPriceCent(long hotelPriceCent) {
        this.hotelPriceCent = hotelPriceCent;
    }

    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }
}
