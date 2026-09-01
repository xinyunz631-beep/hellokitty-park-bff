package com.example.hellokitty.common.order;

import java.util.List;

/**
 * 申达 POS 线下退货成交 MQ 消息，由 thirdparty-service 在 confirmReturnGoods（含旧 POS
 * 负数量退单、正数量兼容退单和深大礼品券退单续跑）成功后发布、order-service 消费后
 * 在 park_order_refund 落退款台账并推进订单退款状态，全程不走支付网关。
 */
public record PosReturnConfirmedMessage(
        String returnId,
        String orderNo,
        long refundAmountCent,
        long totalAmountCent,
        String isFull,
        String sourceReturnBillNo,
        long returnedKcoinCent,
        long returnedActCoinCent,
        List<RefundItem> refundList,
        String returnedAt,
        String traceId,
        List<String> returnedCouponNos
) {

    /**
     * POS 退货明细行，数量为正数，金额为分。
     */
    public record RefundItem(
            String shendaRowNo,
            String productId,
            int quantity,
            long amountCent
    ) {
    }
}
