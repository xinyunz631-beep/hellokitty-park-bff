package com.example.hellokitty.common.order;

/**
 * 智游宝核销状态同步失败明细。
 */
public record ZhiyoubaoStatusSyncFailure(
        String orderNo,
        String code,
        String message
) {
}
