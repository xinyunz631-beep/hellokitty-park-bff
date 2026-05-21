package com.example.hellokitty.promotion.domain;

/**
 * 促销明细类型，门票、商城 SKU、餐饮菜品统一抽象为 item。
 */
public enum PromotionItemType {

    /**
     * 门票票项。
     */
    TICKET,

    /**
     * 商城 SKU。
     */
    SKU,

    /**
     * 餐饮菜品。
     */
    DISH
}
