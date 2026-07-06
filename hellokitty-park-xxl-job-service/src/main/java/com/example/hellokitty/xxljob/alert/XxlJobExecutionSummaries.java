package com.example.hellokitty.xxljob.alert;

import com.example.hellokitty.common.order.OrderAutoRefundFailure;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.order.OrderUnpaidTimeoutCloseResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventorySyncResult;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 整理各 XXL-JOB 任务的飞书摘要字段。
 */
public final class XxlJobExecutionSummaries {

    private XxlJobExecutionSummaries() {
    }

    public static Map<String, Object> holiday(HolidaySyncResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("years", result.years());
        summary.put("fetchedCount", result.fetchedCount());
        summary.put("savedCount", result.savedCount());
        summary.put("cacheCount", result.cacheCount());
        return summary;
    }

    public static Map<String, Object> unpaidClose(OrderUnpaidTimeoutCloseResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("timeoutMinutes", result.timeoutMinutes());
        summary.put("closedOrderCount", result.closedOrderCount());
        summary.put("eventCount", result.eventCount());
        summary.put("releasedInventoryLockCount", result.releasedInventoryLockCount());
        summary.put("releasedPromotionCouponCount", result.releasedPromotionCouponCount());
        summary.put("releasedPromotionSnapshotCount", result.releasedPromotionSnapshotCount());
        return summary;
    }

    public static Map<String, Object> shendaInventory(ShendaMallInventorySyncResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("mallMethodName", result.mallMethodName());
        summary.put("mallFetchedCount", result.mallFetchedCount());
        summary.put("mallMatchedCount", result.mallMatchedCount());
        summary.put("mallUpdatedCount", result.mallUpdatedCount());
        summary.put("mallSkippedCount", result.mallSkippedCount());
        summary.put("h5SalesSource", result.h5SalesSource());
        summary.put("h5SalesFetchedCount", result.h5SalesFetchedCount());
        summary.put("h5SalesMatchedCount", result.h5SalesMatchedCount());
        summary.put("h5SalesUpdatedCount", result.h5SalesUpdatedCount());
        summary.put("h5SalesSkippedCount", result.h5SalesSkippedCount());
        summary.put("hotelMethodName", result.hotelMethodName());
        summary.put("hotelFetchedCount", result.hotelFetchedCount());
        summary.put("hotelMatchedCount", result.hotelMatchedCount());
        summary.put("hotelUpdatedCount", result.hotelUpdatedCount());
        summary.put("hotelSkippedCount", result.hotelSkippedCount());
        return summary;
    }

    public static Map<String, Object> autoRefund(OrderAutoRefundResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("targetDate", result.targetDate());
        summary.put("candidateCount", result.candidateCount());
        summary.put("successCount", result.successCount());
        summary.put("failedCount", result.failedCount());
        summary.put("refundedOrderNos", limit(result.refundedOrderNos(), 10));
        summary.put("failures", limitFailures(result.failures(), 5));
        return summary;
    }

    private static List<String> limit(List<String> values, int limit) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream().limit(limit).toList();
    }

    private static List<Map<String, Object>> limitFailures(List<OrderAutoRefundFailure> failures, int limit) {
        if (failures == null || failures.isEmpty()) {
            return List.of();
        }
        return failures.stream()
                .limit(limit)
                .map(failure -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("orderNo", failure.orderNo());
                    item.put("code", failure.code());
                    item.put("message", failure.message());
                    return item;
                })
                .toList();
    }
}
