package com.example.hellokitty.bff.miniprogram;

/**
 * 小程序官方登录身份换取客户端。
 */
public interface MiniProgramIdentityClient {

    /**
     * 使用前端传来的临时 code 换取官方用户身份。
     */
    MiniProgramIdentity exchangeCode(MiniProgramPlatform platform, String appId, String code);
}
