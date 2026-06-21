package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.order.OrderPageResult;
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
        OrderView sanitizedView = MallRuntimeSanitizer.sanitizeMallOrder(view);
        return new BffOrderView(
                sanitizedView.orderNo(),
                sanitizedView.sceneType(),
                sanitizedView.orderStatus(),
                sanitizedView.paymentChannel(),
                sanitizedView.channel(),
                sanitizedView.originalAmountCent(),
                sanitizedView.freightAmountCent(),
                sanitizedView.discountAmountCent(),
                sanitizedView.freightDiscountCent(),
                sanitizedView.payableAmountCent(),
                sanitizedView.quoteSnapshotNo(),
                sanitizedView.promotionSnapshotNo(),
                sanitizedView.payNo(),
                sanitizedView.paymentStatus(),
                sanitizedView.selectedCouponNos(),
                sanitizedView.contactName(),
                sanitizedView.contactPhone(),
                sanitizedView.remark(),
                sanitizedView.context(),
                sanitizedView.items(),
                sanitizedView.ticketVouchers(),
                sanitizedView.paidAt(),
                sanitizedView.payExpireAt(),
                sanitizedView.createdAt(),
                sanitizedView.updatedAt()
        );
    }

    public static List<BffOrderView> orders(List<OrderView> views) {
        if (views == null) {
            return null;
        }
        return views.stream().map(BffOrderViews::order).toList();
    }

    public static OrderPageResult<BffOrderView> orders(OrderPageResult<OrderView> page) {
        if (page == null) {
            return null;
        }
        return new OrderPageResult<>(
                page.total(),
                orders(page.list()),
                page.page(),
                page.current(),
                page.pageSize(),
                page.hasMore()
        );
    }
}
