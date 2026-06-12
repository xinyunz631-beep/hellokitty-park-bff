package com.example.hellokitty.bff.order;

import com.example.hellokitty.common.order.OrderView;

import java.util.List;

/**
 * Maps internal order-service DTOs to front-facing BFF DTOs.
 */
public final class BffOrderViews {

    private BffOrderViews() {
    }

    public static BffOrderView order(OrderView view) {
        if (view == null) {
            return null;
        }
        return new BffOrderView(
                view.orderNo(),
                view.sceneType(),
                view.orderStatus(),
                view.paymentChannel(),
                view.channel(),
                view.originalAmountCent(),
                view.freightAmountCent(),
                view.discountAmountCent(),
                view.freightDiscountCent(),
                view.payableAmountCent(),
                view.quoteSnapshotNo(),
                view.promotionSnapshotNo(),
                view.contactName(),
                view.contactPhone(),
                view.remark(),
                view.context(),
                view.items(),
                view.ticketVouchers(),
                view.createdAt(),
                view.updatedAt()
        );
    }

    public static List<BffOrderView> orders(List<OrderView> views) {
        if (views == null) {
            return null;
        }
        return views.stream().map(BffOrderViews::order).toList();
    }
}
