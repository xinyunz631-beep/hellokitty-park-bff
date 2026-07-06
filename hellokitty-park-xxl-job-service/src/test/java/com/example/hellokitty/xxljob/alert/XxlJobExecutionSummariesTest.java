package com.example.hellokitty.xxljob.alert;

import com.example.hellokitty.xxljob.inventory.InventoryReplenishmentResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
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
}
