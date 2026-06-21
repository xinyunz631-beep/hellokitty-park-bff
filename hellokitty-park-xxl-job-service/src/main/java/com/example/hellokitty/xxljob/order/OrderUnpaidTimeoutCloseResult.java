package com.example.hellokitty.xxljob.order;

/**
 * 未支付订单超时关闭结果。
 */
public record OrderUnpaidTimeoutCloseResult(
        int timeoutMinutes,
        int eventCount,
        int releasedInventoryLockCount,
        int releasedPromotionCouponCount,
        int releasedPromotionSnapshotCount,
        int closedOrderCount
) {
}
