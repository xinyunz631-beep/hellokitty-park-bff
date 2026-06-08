package com.example.hellokitty.bff.miniprogram;

import org.springframework.util.StringUtils;

/**
 * 小程序官方手机号信息。
 *
 * @param platform        小程序渠道
 * @param appId           小程序 appId
 * @param phoneNumber     官方返回手机号，境外手机号可能带区号
 * @param purePhoneNumber 不带区号手机号
 * @param countryCode     国家或地区码
 */
public record MiniProgramPhoneNumber(
        MiniProgramPlatform platform,

        String appId,

        String phoneNumber,

        String purePhoneNumber,

        String countryCode
) {

    public String profilePhone() {
        return StringUtils.hasText(purePhoneNumber) ? purePhoneNumber : phoneNumber;
    }
}
