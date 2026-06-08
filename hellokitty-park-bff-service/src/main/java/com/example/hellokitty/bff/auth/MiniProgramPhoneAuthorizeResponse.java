package com.example.hellokitty.bff.auth;

import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.crm.BffCrmMemberProfileView;

/**
 * 小程序授权手机号响应。
 *
 * @param platform        当前小程序渠道
 * @param phoneNumber     官方返回手机号，境外手机号可能带区号
 * @param purePhoneNumber 不带区号手机号
 * @param countryCode     国家或地区码
 * @param profile         绑定手机号后的会员资料
 */
public record MiniProgramPhoneAuthorizeResponse(
        MiniProgramPlatform platform,

        String phoneNumber,

        String purePhoneNumber,

        String countryCode,

        BffCrmMemberProfileView profile
) {
}
