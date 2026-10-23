package com.example.hellokitty.adminconfig.dto.thirdparty;

public record WechatSubscribeMessageSendResult(
        boolean accepted,
        int errcode,
        String errmsg,
        String msgid,
        boolean replayed
) {
}
