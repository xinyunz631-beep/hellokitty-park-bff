package com.example.hellokitty.thirdparty.dto.wechat;

/**
 * 微信订阅消息受理结果；不包含 access_token 或原始响应报文。
 */
public record WechatSubscribeMessageResponse(
        boolean accepted,
        int errcode,
        String errmsg,
        String msgid,
        boolean replayed
) {

    public WechatSubscribeMessageResponse asReplay() {
        return new WechatSubscribeMessageResponse(accepted, errcode, errmsg, msgid, true);
    }
}
