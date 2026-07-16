package com.example.hellokitty.common.order;

/**
 * 智游宝订单核销状态同步明细。
 */
public record ZhiyoubaoStatusSyncOrder(
        String orderNo,
        String verificationStatus,
        String verificationStatusDisplay,
        int usedNum,
        int totalNum,
        int returnNum
) {
}
