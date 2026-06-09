package com.example.hellokitty.common.order;

/**
 * 小程序统一订单业务场景。
 */
public enum OrderSceneType {

    /**
     * 乐园票务订单，订单号前缀 TKT。
     */
    TICKET,

    /**
     * 商城商品订单，订单号前缀 MAL。
     */
    MALL,

    /**
     * 酒店客房预订订单，订单号前缀 HTL。
     */
    HOTEL
}
