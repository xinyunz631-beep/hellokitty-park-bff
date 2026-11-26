package com.example.hellokitty.xxljob.alert;

import com.example.hellokitty.common.order.OrderAutoRefundFailure;
import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncFailure;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncOrder;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.xxljob.coupon.CouponExpiryReminderResult;
import com.example.hellokitty.xxljob.holiday.HolidaySyncResult;
import com.example.hellokitty.xxljob.inventory.InventoryReplenishmentResult;
import com.example.hellokitty.xxljob.order.OrderUnpaidTimeoutCloseResult;
import com.example.hellokitty.xxljob.shenda.ShendaMallInventoryChangedItem;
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

    public static Map<String, Object> couponExpiryReminder(CouponExpiryReminderResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("targetDate", result.targetDate());
        summary.put("candidateCount", result.candidateCount());
        summary.put("queuedCount", result.queuedCount());
        summary.put("alreadyQueuedCount", result.dryRun()
                ? 0
                : Math.max(0, result.candidateCount() - result.queuedCount()));
        summary.put("wouldQueueCount", result.dryRun() ? result.candidateCount() : 0);
        summary.put("dryRun", result.dryRun());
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
        summary.put("mallInsertedCount", result.mallInsertedItems().size());
        if (!result.mallInsertedItems().isEmpty()) {
            summary.put("mallInsertedItems", limitChangedItems(result.mallInsertedItems(), 10));
        }
        if (!result.mallUpdatedItems().isEmpty()) {
            summary.put("mallUpdatedItems", limitChangedItems(result.mallUpdatedItems(), 10));
        }
        if (!disabled(result.hotelMethodName())) {
            summary.put("hotelMethodName", result.hotelMethodName());
            summary.put("hotelFetchedCount", result.hotelFetchedCount());
            summary.put("hotelMatchedCount", result.hotelMatchedCount());
            summary.put("hotelUpdatedCount", result.hotelUpdatedCount());
            summary.put("hotelSkippedCount", result.hotelSkippedCount());
        }
        return summary;
    }

    public static Map<String, Object> inventoryReplenishment(InventoryReplenishmentResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("targetStock", result.targetStock());
        summary.put("ticketStartDate", result.ticketStartDate());
        summary.put("ticketEndDate", result.ticketEndDate());
        summary.put("hotelStartDate", result.hotelStartDate());
        summary.put("hotelEndDate", result.hotelEndDate());
        summary.put("ticketUpdatedCount", result.ticketUpdatedCount());
        summary.put("ticketInsertedCount", result.ticketInsertedCount());
        summary.put("hotelRatePlanUpdatedCount", result.hotelRatePlanUpdatedCount());
        summary.put("hotelInventoryUpdatedCount", result.hotelInventoryUpdatedCount());
        summary.put("hotelInventoryInsertedCount", result.hotelInventoryInsertedCount());
        summary.put("batchNo", result.batchNo());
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

    public static Map<String, Object> zhiyoubaoStatusSync(ZhiyoubaoStatusSyncResult result) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("startDate", result.startDate());
        summary.put("endDate", result.endDate());
        summary.put("candidateCount", result.candidateCount());
        summary.put("successCount", result.successCount());
        summary.put("failedCount", result.failedCount());
        summary.put("syncedOrders", limitZhiyoubaoOrders(result.syncedOrders(), 10));
        summary.put("failures", limitZhiyoubaoFailures(result.failures(), 5));
        return summary;
    }

    private static List<String> limit(List<String> values, int limit) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream().limit(limit).toList();
    }

    private static List<Map<String, Object>> limitChangedItems(List<ShendaMallInventoryChangedItem> items, int limit) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        return items.stream()
                .limit(limit)
                .map(item -> {
                    Map<String, Object> value = new LinkedHashMap<>();
                    value.put("productCode", item.productCode());
                    value.put("goodsName", item.goodsName());
                    value.put("stock", item.stock());
                    return value;
                })
                .toList();
    }

    private static boolean disabled(String value) {
        return value == null || value.isBlank() || "disabled".equalsIgnoreCase(value) || "none".equalsIgnoreCase(value);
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

    private static List<Map<String, Object>> limitZhiyoubaoFailures(
            List<ZhiyoubaoStatusSyncFailure> failures,
            int limit
    ) {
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

    private static List<Map<String, Object>> limitZhiyoubaoOrders(
            List<ZhiyoubaoStatusSyncOrder> orders,
            int limit
    ) {
        if (orders == null || orders.isEmpty()) {
            return List.of();
        }
        return orders.stream()
                .limit(limit)
                .map(order -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("orderNo", order.orderNo());
                    item.put("verificationStatus", order.verificationStatusDisplay());
                    item.put("usedNum", order.usedNum());
                    item.put("totalNum", order.totalNum());
                    item.put("returnNum", order.returnNum());
                    return item;
                })
                .toList();
    }
}
