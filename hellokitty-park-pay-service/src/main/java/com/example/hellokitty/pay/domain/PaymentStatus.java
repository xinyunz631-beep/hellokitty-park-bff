package com.example.hellokitty.pay.domain;

import com.baomidou.mybatisplus.annotation.EnumValue;

/**
 * 支付流水状态。
 */
public enum PaymentStatus {

    /**
     * 已创建本地支付流水。
     */
    INIT("INIT"),

    /**
     * 已向支付渠道发起预支付。
     */
    PAYING("PAYING"),

    /**
     * 渠道回调确认支付成功。
     */
    PAID("PAID"),

    /**
     * 支付失败。
     */
    FAILED("FAILED"),

    /**
     * 已关闭。
     */
    CLOSED("CLOSED");

    @EnumValue
    private final String value;

    PaymentStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
