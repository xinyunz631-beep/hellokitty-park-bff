package com.example.hellokitty.bff.miniprogram;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/**
 * BFF 支持的小程序渠道。
 */
public enum MiniProgramPlatform {

    /**
     * 微信小程序。
     */
    WECHAT,

    /**
     * 支付宝小程序。
     */
    ALIPAY;

    /**
     * 兼容前端传入的小写渠道值。
     */
    @JsonCreator
    public static MiniProgramPlatform from(String value) {
        return MiniProgramPlatform.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * 对外统一返回大写渠道值。
     */
    @JsonValue
    public String value() {
        return name();
    }
}
