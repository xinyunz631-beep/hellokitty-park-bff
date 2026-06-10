package com.example.hellokitty.adminconfig.client;

import com.fasterxml.jackson.annotation.JsonAlias;

/**
 * admin-config 调用 thirdparty-service 的智游宝核销请求。
 */
public record ZhiyoubaoVerificationRequest(
        @JsonAlias("couponNo")
        String couponCode,

        @JsonAlias({"deviceCode", "terminalNo"})
        String deviceNo
) {
}
