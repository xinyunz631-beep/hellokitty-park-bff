package com.example.hellokitty.bff.miniprogram;

/**
 * 小程序官方登录身份换取客户端。
 */
public interface MiniProgramIdentityClient {

    /**
     * 使用前端传来的临时 code 换取官方用户身份。
     */
    MiniProgramIdentity exchangeCode(MiniProgramPlatform platform, String appId, String code);

    /**
     * 使用前端传来的手机号授权凭证换取官方手机号。
     */
    MiniProgramPhoneNumber getPhoneNumber(MiniProgramPlatform platform, String appId, MiniProgramPhoneCredential credential);
}
