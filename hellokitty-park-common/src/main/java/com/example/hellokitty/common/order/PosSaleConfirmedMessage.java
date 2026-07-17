package com.example.hellokitty.common.order;

import java.util.List;

/**
 * 申达 POS 线下销售成交 MQ 消息，由 thirdparty-service 在 confirmOrder 成功后发布、
 * order-service 消费后在 park_order 落一笔已支付已履约的线下订单台账。
 */
public record PosSaleConfirmedMessage(
        String orderNo,
        String memberNo,
        String externalUserId,
        String memberLevel,
        String sceneType,
        String storeId,
        String storeType,
        long originalAmountCent,
        long discountAmountCent,
        long payableAmountCent,
        long kcoinAmountCent,
        long actCoinAmountCent,
        long cashAmountCent,
        String paymentChannel,
        String checkOutPaymentId,
        String quoteSnapshotNo,
        String promotionSnapshotNo,
        List<String> selectedCouponNos,
        List<Item> items,
        String paidAt,
        String traceId
) {

    /**
     * POS 销售明细行，金额均为分，itemType 沿用促销试算的 SKU/DISH 规则。
     */
    public record Item(
            String lineNo,
            String itemId,
            String itemType,
            String itemName,
            long unitPriceCent,
            int quantity,
            long amountCent,
            String shendaRowNo
    ) {
    }
}
