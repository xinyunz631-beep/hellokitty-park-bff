package com.example.hellokitty.bff.miniprogram;

/**
 * 小程序手机号授权凭证。
 *
 * @param code          微信 getPhoneNumber 返回的动态 code
 * @param response      支付宝 my.getPhoneNumber 返回的加密响应串
 * @param encryptedData 支付宝加密响应串的兼容字段
 * @param sign          支付宝返回签名
 * @param signType      支付宝签名类型
 */
public record MiniProgramPhoneCredential(
        String code,

        String response,

        String encryptedData,

        String sign,

        String signType
) {
}
