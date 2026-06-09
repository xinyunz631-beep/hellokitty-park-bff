package com.example.hellokitty.promotion.domain;

/**
 * 促销适用业务场景。
 */
public enum PromotionSceneType {

    /**
     * 全场景配置，仅用于控制台配置和节假日规则，不作为下单试算场景。
     */
    ALL,

    /**
     * 乐园门票、年卡、套票等售票场景。
     */
    TICKET,

    /**
     * 乐园商城、周边商品售卖场景。
     */
    MALL,

    /**
     * 园区餐饮点餐、外卖配送场景。
     */
    DINING,

    /**
     * 酒店客房预订场景。
     */
    HOTEL
}
