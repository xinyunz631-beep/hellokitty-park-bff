package com.example.hellokitty.promotion.domain;

/**
 * 用户优惠券状态。
 */
public enum CouponStatus {

    /**
     * 可使用。
     */
    AVAILABLE,

    /**
     * 已被订单锁定，等待支付。
     */
    LOCKED,

    /**
     * 已支付核销。
     */
    USED,

    /**
     * 已过期。
     */
    EXPIRED,

    /**
     * 已作废。
     */
    VOIDED,

    /**
     * 已退款返还。
     */
    RETURNED,

    /**
     * 已停用。
     */
    DISABLED,

    /**
     * 已冻结。
     */
    FROZEN
}
