package com.example.hellokitty.bff.auth;

/**
 * 小程序授权手机号请求。
 *
 * @param code          微信 getPhoneNumber 返回的动态 code
 * @param response      支付宝 my.getPhoneNumber 返回的加密响应串
 * @param encryptedData 支付宝加密响应串的兼容字段
 * @param sign          支付宝返回签名，配置支付宝公钥后后端会验签
 * @param signType      支付宝签名类型，默认 RSA2
 */
public record MiniProgramPhoneAuthorizeRequest(
        String code,

        String response,

        String encryptedData,

        String sign,

        String signType
) {
}
