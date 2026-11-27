package com.example.hellokitty.thirdparty.client.wechat;

import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageRequest;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WechatMiniProgramSubscribeMessageClientFallbackTest {

    @Test
    void shouldFallbackNonNumericAmountFieldToZeroYuan() {
        Map<String, Map<String, String>> data = new LinkedHashMap<>();
        data.put("thing1", Map.of("value", "单人门票5折券"));
        data.put("amount2", Map.of("value", "专享"));
        data.put("time3", Map.of("value", "2026-12-28 12:49"));
        WechatSubscribeMessageRequest request = new WechatSubscribeMessageRequest(
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                data,
                "pkg-member/pages/coupons/index",
                "formal",
                "zh_CN",
                "HKP-COUPON-ISSUED:TEST-01"
        );

        WechatSubscribeMessageRequest fallback = WechatMiniProgramSubscribeMessageClient.withNumericAmountFallback(request);

        assertThat(fallback).isNotNull();
        assertThat(fallback.data().get("amount2")).containsEntry("value", "0元");
        assertThat(fallback.data().get("thing1")).containsEntry("value", "单人门票5折券");
        assertThat(fallback.idempotencyKey()).isEqualTo("HKP-COUPON-ISSUED:TEST-01");
    }

    @Test
    void shouldSkipFallbackWhenAmountFieldIsAlreadyNumeric() {
        WechatSubscribeMessageRequest cashRequest = new WechatSubscribeMessageRequest(
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                Map.of("amount2", Map.of("value", "￥20.5")),
                null,
                null,
                "zh_CN",
                "HKP-COUPON-ISSUED:TEST-02"
        );
        WechatSubscribeMessageRequest zeroRequest = new WechatSubscribeMessageRequest(
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                Map.of("amount2", Map.of("value", "0元")),
                null,
                null,
                "zh_CN",
                "HKP-COUPON-ISSUED:TEST-03"
        );

        assertThat(WechatMiniProgramSubscribeMessageClient.withNumericAmountFallback(cashRequest)).isNull();
        assertThat(WechatMiniProgramSubscribeMessageClient.withNumericAmountFallback(zeroRequest)).isNull();
    }
}
