package com.example.hellokitty.order.service;

import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;

/**
 * 深大零售单据支付方式编码。
 */
enum ShendaPaymentType {

    ONLINE_COUPON("25", "线上优惠券"),
    CARD_COIN("78", "卡币支付"),
    ACTIVITY_COIN("79", "活动币支付"),
    WECHAT("98", "微信"),
    ALIPAY("99", "支付宝");

    private static final Map<String, ShendaPaymentType> CHANNEL_MAPPING = Map.ofEntries(
            Map.entry("COUPON", ONLINE_COUPON),
            Map.entry("ONLINE_COUPON", ONLINE_COUPON),
            Map.entry("COUPON_PAY", ONLINE_COUPON),
            Map.entry("CARD_COIN", CARD_COIN),
            Map.entry("KCOIN", CARD_COIN),
            Map.entry("K_COIN", CARD_COIN),
            Map.entry("CARD_PAY", CARD_COIN),
            Map.entry("ACTIVITY_COIN", ACTIVITY_COIN),
            Map.entry("ACTIVITY_PAY", ACTIVITY_COIN),
            Map.entry("WECHAT", WECHAT),
            Map.entry("WX", WECHAT),
            Map.entry("WEIXIN", WECHAT),
            Map.entry("ALIPAY", ALIPAY)
    );

    private final String code;

    private final String label;

    ShendaPaymentType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    static String codeOf(String paymentChannel) {
        if (!StringUtils.hasText(paymentChannel)) {
            return WECHAT.code;
        }
        String normalized = paymentChannel.trim().toUpperCase(Locale.ROOT);
        for (ShendaPaymentType type : values()) {
            if (type.code.equals(normalized)) {
                return type.code;
            }
        }
        return CHANNEL_MAPPING.getOrDefault(normalized, WECHAT).code;
    }

    String label() {
        return label;
    }
}
