package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.mapper.CouponNotificationCouponRow;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 按券实例和模板事实生成微信订阅消息字段。
 */
@Component
public class CouponNotificationMessageDataFactory {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(SHANGHAI);

    /** 生成优惠券到账模板字段。 */
    public Map<String, Map<String, String>> issued(CouponNotificationCouponRow coupon) {
        Map<String, Map<String, String>> data = new LinkedHashMap<>();
        data.put("thing1", value(limit(coupon.couponName(), 20)));
        data.put("amount2", value(limit(amountText(coupon), 10)));
        data.put("time3", value(formatTime(coupon)));
        data.put("thing4", value(limit(issuedUsageHint(coupon), 20)));
        data.put("time6", value(TIME_FORMAT.format(coupon.issuedAt())));
        return data;
    }

    /** 生成优惠券到期提醒模板字段。 */
    public Map<String, Map<String, String>> expiryReminder(CouponNotificationCouponRow coupon) {
        Map<String, Map<String, String>> data = new LinkedHashMap<>();
        data.put("thing1", value(limit(coupon.couponName(), 20)));
        data.put("time3", value(formatTime(coupon)));
        data.put("number5", value("1"));
        data.put("thing4", value(limit(usageHint(coupon), 20)));
        return data;
    }

    private String formatTime(CouponNotificationCouponRow coupon) {
        return coupon.validEndAt() == null ? "" : TIME_FORMAT.format(coupon.validEndAt());
    }

    /**
     * 微信订阅消息 amount.DATA 只允许“币种符号 + 纯数字（可带小数）”或“纯数字 + 元”，
     * 传“5折”等非金额单位会触发微信 47003 参数错误；折扣券/礼品券等无固定面额券统一输出 0元。
     */
    private String amountText(CouponNotificationCouponRow coupon) {
        Long amountCent = coupon.discountAmountCent();
        if (amountCent != null && amountCent > 0) {
            return "￥" + BigDecimal.valueOf(amountCent, 2).stripTrailingZeros().toPlainString();
        }
        return "0元";
    }

    private String issuedUsageHint(CouponNotificationCouponRow coupon) {
        String hint = usageHint(coupon);
        String discountRate = discountRateText(coupon);
        if (discountRate == null || hint.contains("折")) {
            return hint;
        }
        return discountRate + "，" + hint;
    }

    private String discountRateText(CouponNotificationCouponRow coupon) {
        String type = coupon.couponType() == null ? "" : coupon.couponType().trim().toLowerCase();
        if (!type.contains("percent") && !type.contains("discount")) {
            return null;
        }
        BigDecimal percent = coupon.discountPercent();
        if (percent == null || percent.signum() <= 0) {
            return null;
        }
        BigDecimal rate = percent.compareTo(BigDecimal.TEN) > 0
                ? percent.divide(BigDecimal.TEN, 1, RoundingMode.HALF_UP)
                : percent.stripTrailingZeros();
        return rate.stripTrailingZeros().toPlainString() + "折";
    }

    private String usageHint(CouponNotificationCouponRow coupon) {
        return firstText(
                coupon.applicableScopeText(),
                coupon.usageThresholdText(),
                coupon.claimSourceText(),
                "请在有效期内使用"
        );
    }

    private static Map<String, String> value(String value) {
        return Map.of("value", value);
    }

    private static String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "优惠券";
    }

    private static String limit(String value, int maxCodePoints) {
        String normalized = StringUtils.hasText(value) ? value.trim() : "优惠券";
        int codePointCount = normalized.codePointCount(0, normalized.length());
        if (codePointCount <= maxCodePoints) {
            return normalized;
        }
        return normalized.substring(0, normalized.offsetByCodePoints(0, maxCodePoints));
    }
}
