package com.example.hellokitty.xxljob.alert;

import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncFailure;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncOrder;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.xxljob.inventory.InventoryReplenishmentResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class XxlJobExecutionSummariesTest {

    @Test
    void shendaInventoryShouldOnlyExposeMallInventoryAndHideH5SalesStats() {
        ShendaMallInventorySyncResult result = new ShendaMallInventorySyncResult(
                "getStorageCountInfo",
                "disabled",
                100,
                96,
                8,
                4,
                0,
                0,
                0,
                0
        );

        Map<String, Object> summary = XxlJobExecutionSummaries.shendaInventory(result);

        assertThat(summary).containsEntry("mallMethodName", "getStorageCountInfo");
        assertThat(summary).containsEntry("mallUpdatedCount", 8);
        assertThat(summary).doesNotContainKeys(
                "h5SalesSource",
                "h5SalesFetchedCount",
                "h5SalesMatchedCount",
                "h5SalesUpdatedCount",
                "h5SalesSkippedCount",
                "hotelMethodName",
                "hotelFetchedCount",
                "hotelMatchedCount",
                "hotelUpdatedCount",
                "hotelSkippedCount"
        );
    }

    @Test
    void inventoryReplenishmentShouldExposeTicketAndHotelCounts() {
        InventoryReplenishmentResult result = new InventoryReplenishmentResult(
                LocalDate.parse("2026-07-06"),
                LocalDate.parse("2026-12-31"),
                LocalDate.parse("2026-07-06"),
                LocalDate.parse("2026-08-31"),
                99999,
                1,
                2,
                3,
                4,
                5,
                "HINV-AUTO-20260706004500000"
        );

        Map<String, Object> summary = XxlJobExecutionSummaries.inventoryReplenishment(result);

        assertThat(summary).containsEntry("targetStock", 99999);
        assertThat(summary).containsEntry("ticketUpdatedCount", 1);
        assertThat(summary).containsEntry("ticketInsertedCount", 2);
        assertThat(summary).containsEntry("hotelRatePlanUpdatedCount", 3);
        assertThat(summary).containsEntry("hotelInventoryUpdatedCount", 4);
        assertThat(summary).containsEntry("hotelInventoryInsertedCount", 5);
        assertThat(summary).containsEntry("batchNo", "HINV-AUTO-20260706004500000");
    }

    @Test
    void zhiyoubaoStatusSyncShouldExposeCountsAndFailures() {
        ZhiyoubaoStatusSyncResult result = new ZhiyoubaoStatusSyncResult(
                LocalDate.of(2026, 7, 10),
                LocalDate.of(2026, 7, 11),
                2,
                1,
                1,
                List.of("TKT2026071116131648385222B"),
                List.of(new ZhiyoubaoStatusSyncOrder(
                        "TKT2026071116131648385222B",
                        "VERIFIED",
                        "已核销",
                        1,
                        1,
                        0
                )),
                List.of(new ZhiyoubaoStatusSyncFailure(
                        "TKT202607111627217229J2229",
                        "ORDER_ZHIYOUBAO_QUERY_FAILED",
                        "智游宝查询失败"
                ))
        );

        Map<String, Object> summary = XxlJobExecutionSummaries.zhiyoubaoStatusSync(result);

        assertThat(summary).containsEntry("startDate", LocalDate.of(2026, 7, 10));
        assertThat(summary).containsEntry("endDate", LocalDate.of(2026, 7, 11));
        assertThat(summary).containsEntry("candidateCount", 2);
        assertThat(summary).containsEntry("successCount", 1);
        assertThat(summary).containsEntry("failedCount", 1);
        assertThat(summary.get("syncedOrders").toString())
                .contains("TKT2026071116131648385222B", "verificationStatus=已核销", "usedNum=1", "totalNum=1");
        assertThat(summary.get("failures").toString()).contains("TKT202607111627217229J2229");
    }
}
