package com.example.hellokitty.xxljob.alert;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class XxlJobFeishuCardBuilderTest {

    @Test
    void buildShouldRenderSuccessCardWithCoreJobFactsAndSummary() {
        XxlJobFeishuCardBuilder builder = new XxlJobFeishuCardBuilder();

        Map<String, Object> card = builder.build(new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260706051000001",
                "PROD",
                "orderUnpaidTimeoutCloseJobHandler",
                "未支付订单超时关闭",
                "30",
                XxlJobExecutionStatus.SUCCESS,
                OffsetDateTime.parse("2026-07-06T01:00:00+08:00"),
                OffsetDateTime.parse("2026-07-06T01:00:02+08:00"),
                2000L,
                Map.of("closedOrderCount", 4, "releasedPromotionCouponCount", 2),
                null,
                null
        ));

        String rendered = card.toString();
        assertThat(rendered).contains("PROD");
        assertThat(rendered).contains("未支付订单超时关闭");
        assertThat(rendered).contains("orderUnpaidTimeoutCloseJobHandler");
        assertThat(rendered).contains("成功");
        assertThat(rendered).contains("closedOrderCount");
        assertThat(rendered).contains("releasedPromotionCouponCount");
    }

    @Test
    void buildShouldRenderFailureCardWithTrimmedErrorMessage() {
        XxlJobFeishuCardBuilder builder = new XxlJobFeishuCardBuilder();

        Map<String, Object> card = builder.build(new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260706051000002",
                "PROD",
                "ticketNoShowAutoRefundJobHandler",
                "未核销票务自动退款",
                "",
                XxlJobExecutionStatus.FAILED,
                OffsetDateTime.parse("2026-07-06T02:00:00+08:00"),
                OffsetDateTime.parse("2026-07-06T02:00:01+08:00"),
                1000L,
                Map.of(),
                "IllegalStateException",
                "refund failed because remote order service returned 500"
        ));

        String rendered = card.toString();
        assertThat(rendered).contains("失败");
        assertThat(rendered).contains("IllegalStateException");
        assertThat(rendered).contains("refund failed");
    }
}
