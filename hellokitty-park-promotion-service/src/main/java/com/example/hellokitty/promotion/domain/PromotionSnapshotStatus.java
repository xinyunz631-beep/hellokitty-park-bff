package com.example.hellokitty.promotion.domain;

/**
 * 促销快照生命周期状态。
 */
public enum PromotionSnapshotStatus {

    /**
     * 已试算，还未下单锁定。
     */
    QUOTED,

    /**
     * 已下单锁定优惠和优惠券。
     */
    LOCKED,

    /**
     * 支付成功后已核销。
     */
    USED,

    /**
     * 订单取消或支付超时后已释放。
     */
    RELEASED
}
