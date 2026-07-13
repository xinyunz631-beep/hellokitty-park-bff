package com.example.hellokitty.thirdparty.repository;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * POS 礼品券深大退单补偿任务。
 */
public record PosShendaRefundTask(
        String orderId,
        String originalBillNo,
        String refundBillNo,
        String canonicalRequestHash,
        String returnId,
        String payloadHash,
        Map<String, Object> contextPayload,
        Map<String, Object> requestPayload,
        PosShendaRefundStage stage,
        PosShendaRefundTaskStatus taskStatus,
        int retryCount,
        int maxRetryCount,
        OffsetDateTime nextRetryAt,
        String leaseOwner,
        String leaseToken,
        OffsetDateTime leaseUntil,
        String lastErrorCode,
        String lastErrorMessage,
        int manualRetryCount,
        String lastReopenedBy,
        String lastReopenedReason,
        OffsetDateTime lastReopenedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime completedAt,
        long version
) {

    public static final String CONTEXT_PRODUCT_INFO = "productInfo";
    public static final String CONTEXT_RETURN_RESPONSE = "returnResponse";
    public static final String CONTEXT_COUPON_NOS = "couponNos";
    public static final String CONTEXT_SOURCE_RETURN_BILL_NO = "sourceReturnBillNo";

    public PosShendaRefundTask {
        contextPayload = immutableMap(contextPayload);
        requestPayload = immutableMap(requestPayload);
    }

    /**
     * 首次创建任务时的不可变输入。相同 orderId 再次 prepare 只返回第一份任务。
     */
    public record Draft(
            String orderId,
            String originalBillNo,
            String refundBillNo,
            String canonicalRequestHash,
            String returnId,
            String payloadHash,
            Map<String, Object> contextPayload,
            Map<String, Object> requestPayload,
            int maxRetryCount
    ) {

        public Draft {
            contextPayload = immutableMap(contextPayload);
            requestPayload = immutableMap(requestPayload);
        }
    }

    /**
     * prepare 结果；created=false 表示命中同一原单第一写入者留下的任务。
     */
    public record PrepareResult(PosShendaRefundTask task, boolean created) {
    }

    private static Map<String, Object> immutableMap(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }
}
