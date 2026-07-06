package com.example.hellokitty.xxljob.alert;

import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;
import org.junit.jupiter.api.Test;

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
}
