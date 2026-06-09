package com.example.hellokitty.pay.domain;

import com.baomidou.mybatisplus.annotation.EnumValue;

/**
 * 支付操作留痕类型。
 */
public enum PaymentOperationType {

    /**
     * 创建预支付并拉起渠道支付。
     */
    PREPAY("PREPAY"),

    /**
     * 支付渠道异步回调。
     */
    CALLBACK("CALLBACK"),

    /**
     * 主动查询渠道支付订单。
     */
    QUERY("QUERY"),

    /**
     * 发起支付退款。
     */
    REFUND("REFUND");

    @EnumValue
    private final String value;

    PaymentOperationType(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
