package com.example.hellokitty.pay.domain;

import com.baomidou.mybatisplus.annotation.EnumValue;

/**
 * 支付操作留痕结果。
 */
public enum PaymentOperationStatus {

    /**
     * 渠道调用或回调处理成功。
     */
    SUCCESS("SUCCESS"),

    /**
     * 渠道调用、回调解析或本地处理失败。
     */
    FAILED("FAILED"),

    /**
     * 回调或查询未改变支付流水状态。
     */
    IGNORED("IGNORED");

    @EnumValue
    private final String value;

    PaymentOperationStatus(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}
