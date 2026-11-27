package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.mapper.CouponNotificationCouponRow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CouponNotificationMessageDataFactoryTest {

    private final CouponNotificationMessageDataFactory factory = new CouponNotificationMessageDataFactory();

    @Test
    void issuedShouldFormatPercentCouponAmountAsValidWechatAmountAndKeepDiscountInHint() {
        CouponNotificationCouponRow coupon = new CouponNotificationCouponRow(
                "HKP-CP-001",
                "HKP-MEM-001",
                "WECHAT",
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                "单人门票5折券",
                "PERCENT",
                new BigDecimal("50.00"),
                0L,
                "仅限单张工作日成人票可用",
                "限门票订单使用",
                "招商银行Hello Kitty信用卡客户",
                OffsetDateTime.parse("2026-11-27T11:55:09+08:00"),
                OffsetDateTime.parse("2026-12-28T11:55:09+08:00"),
                "AVAILABLE"
        );

        Map<String, Map<String, String>> data = factory.issued(coupon);

        assertThat(data.get("thing1")).containsEntry("value", "单人门票5折券");
        assertThat(data.get("amount2")).containsEntry("value", "0元");
        assertThat(data.get("time3")).containsEntry("value", "2026-12-28 11:55");
        assertThat(data.get("thing4")).containsEntry("value", "5折，限门票订单使用");
        assertThat(data.get("time6")).containsEntry("value", "2026-11-27 11:55");
    }

    @Test
    void issuedShouldFormatCashCouponAmountWithYuanSymbol() {
        CouponNotificationCouponRow coupon = new CouponNotificationCouponRow(
                "HKP-CP-002",
                "HKP-MEM-001",
                "WECHAT",
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                "商城满100减20元券",
                "AMOUNT",
                null,
                2050L,
                "满100元可用",
                "限官方商城使用",
                "后台发放",
                OffsetDateTime.parse("2026-11-27T12:00:00+08:00"),
                OffsetDateTime.parse("2026-12-27T23:59:00+08:00"),
                "AVAILABLE"
        );

        Map<String, Map<String, String>> data = factory.issued(coupon);

        assertThat(data.get("amount2")).containsEntry("value", "￥20.5");
        assertThat(data.get("thing4")).containsEntry("value", "限官方商城使用");
    }

    @Test
    void issuedShouldFormatGiftCouponAmountAsZeroYuan() {
        CouponNotificationCouponRow coupon = new CouponNotificationCouponRow(
                "HKP-CP-003",
                "HKP-MEM-001",
                "WECHAT",
                "wx3db156506a4975a5",
                "HKP-OPENID-001",
                "新人礼-小礼物",
                "GIFT",
                null,
                0L,
                "按券面规则使用",
                "园内顽乐馆店铺领取",
                "新人注册发放",
                OffsetDateTime.parse("2026-11-27T12:00:00+08:00"),
                OffsetDateTime.parse("2027-05-25T17:29:00+08:00"),
                "AVAILABLE"
        );

        Map<String, Map<String, String>> data = factory.issued(coupon);

        assertThat(data.get("amount2")).containsEntry("value", "0元");
        assertThat(data.get("thing4")).containsEntry("value", "园内顽乐馆店铺领取");
    }
}
