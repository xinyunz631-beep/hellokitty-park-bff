package com.example.hellokitty.pay.domain;

import com.baomidou.mybatisplus.annotation.EnumValue;

/**
 * 支付渠道。
 */
public enum PaymentChannel {

    /**
     * 微信支付。
     */
    WECHAT("WECHAT"),

    /**
     * 支付宝支付。
     */
    ALIPAY("ALIPAY");

    @EnumValue
    private final String value;

    PaymentChannel(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
