package com.example.hellokitty.xxljob.alert;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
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

    @Test
    void buildShouldRenderMallInventoryChangedItemsAsReadableLines() {
        XxlJobFeishuCardBuilder builder = new XxlJobFeishuCardBuilder();

        Map<String, Object> card = builder.build(new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260706051000003",
                "PROD-TEST",
                "shendaMallInventorySyncJobHandler",
                "[测试] 深大商城库存同步",
                "mall=getStorageCountInfo,storage=001041",
                XxlJobExecutionStatus.SUCCESS,
                OffsetDateTime.parse("2026-07-06T00:30:00+08:00"),
                OffsetDateTime.parse("2026-07-06T00:30:02+08:00"),
                2000L,
                Map.of(
                        "mallUpdatedCount", 1,
                        "mallUpdatedItems", List.of(Map.of(
                                "productCode", "11012009607",
                                "goodsName", "Hello Kitty 发箍",
                                "stock", 15
                        )),
                        "mallInsertedCount", 1,
                        "mallInsertedItems", List.of(Map.of(
                                "productCode", "20100066527",
                                "goodsName", "库存同步补录商品",
                                "stock", 7
                        ))
                ),
                null,
                null
        ));

        String rendered = card.toString();
        assertThat(rendered).contains("mallUpdatedItems");
        assertThat(rendered).contains("商品编码：11012009607");
        assertThat(rendered).contains("商品名称：Hello Kitty 发箍");
        assertThat(rendered).contains("库存：15");
        assertThat(rendered).contains("mallInsertedItems");
        assertThat(rendered).contains("商品编码：20100066527");
        assertThat(rendered).contains("商品名称：库存同步补录商品");
        assertThat(rendered).contains("库存：7");
    }

    @Test
    void buildShouldRenderZhiyoubaoVerificationStatusPerOrder() {
        XxlJobFeishuCardBuilder builder = new XxlJobFeishuCardBuilder();

        Map<String, Object> card = builder.build(new XxlJobExecutionAlertMessage(
                "HKP-XXL-20260716123000001",
                "PROD",
                "zhiyoubaoTicketStatusSyncJobHandler",
                "智游宝待核销票务状态同步",
                "",
                XxlJobExecutionStatus.SUCCESS,
                OffsetDateTime.parse("2026-07-16T12:30:00+08:00"),
                OffsetDateTime.parse("2026-07-16T12:30:02+08:00"),
                2000L,
                Map.of("syncedOrders", List.of(Map.of(
                        "orderNo", "TKT2026071510344487785222R",
                        "verificationStatus", "已核销",
                        "usedNum", 1,
                        "totalNum", 1,
                        "returnNum", 0
                ))),
                null,
                null
        ));

        String rendered = card.toString();
        assertThat(rendered).contains("syncedOrders");
        assertThat(rendered).contains("orderNo=TKT2026071510344487785222R");
        assertThat(rendered).contains("verificationStatus=已核销");
        assertThat(rendered).contains("usedNum=1");
        assertThat(rendered).contains("totalNum=1");
    }
}
