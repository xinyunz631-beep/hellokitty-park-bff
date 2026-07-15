package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.promotion.OrderCouponFactView;
import com.example.hellokitty.common.promotion.OrderRejectedCouponView;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Maps internal order-service DTOs to front-facing BFF DTOs.
 */
public final class BffOrderViews {

    private BffOrderViews() {
    }

    public static BffOrderView order(OrderView view) {
        return order(view, null);
    }

    public static BffOrderView order(OrderView view, PromotionOrderCouponFactsView facts) {
        if (view == null) {
            return null;
        }
        OrderView sanitizedView = MallRuntimeSanitizer.sanitizeMallOrder(view);
        return new BffOrderView(
                sanitizedView.orderNo(),
                sanitizedView.sceneType(),
                frontOrderStatus(sanitizedView),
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
                facts == null ? null : facts.appliedCouponNos(),
                facts == null ? null : facts.lockedCouponNos(),
                facts == null ? null : facts.releasedCouponNos(),
                facts == null ? null : facts.refundReturnedCouponNos(),
                mapCoupons(facts == null ? null : facts.selectedCoupons(), sanitizedView.selectedCouponNos()),
                mapCoupons(facts == null ? null : facts.appliedCoupons(), facts == null ? null : facts.appliedCouponNos()),
                mapCoupons(facts == null ? null : facts.lockedCoupons(), facts == null ? null : facts.lockedCouponNos()),
                mapCoupons(facts == null ? null : facts.releasedCoupons(), facts == null ? null : facts.releasedCouponNos()),
                mapCoupons(facts == null ? null : facts.refundReturnedCoupons(), facts == null ? null : facts.refundReturnedCouponNos()),
                mapRejectedCoupons(facts == null ? null : facts.rejectedCoupons()),
                sanitizedView.contactName(),
                sanitizedView.contactPhone(),
                sanitizedView.remark(),
                sanitizedView.context(),
                sanitizedView.items(),
                sanitizedView.ticketVouchers(),
                sanitizedView.annualCards(),
                sanitizedView.paidAt(),
                sanitizedView.payExpireAt(),
                sanitizedView.createdAt(),
                sanitizedView.updatedAt()
        );
    }

    private static String frontOrderStatus(OrderView view) {
        Map<String, String> context = view.context();
        String status = firstText(
                context == null ? null : context.get("aftersaleStatus"),
                context == null ? null : context.get("refundApplyStatus"),
                context == null ? null : context.get("aftersaleStatusRaw"),
                context == null ? null : context.get("refundApplyStatusRaw")
        );
        if (isActiveAftersaleStatus(status)) {
            return "REFUND_REQUESTED";
        }
        return view.orderStatus();
    }

    private static boolean isActiveAftersaleStatus(String status) {
        String normalized = firstText(status).replace("-", "_").toLowerCase(Locale.ROOT);
        return "pending_review".equals(normalized)
                || "pendingreview".equals(normalized)
                || "processing".equals(normalized)
                || "approved".equals(normalized);
    }

    private static String firstText(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private static List<BffOrderCouponView> mapCoupons(List<OrderCouponFactView> coupons, List<String> fallbackCouponNos) {
        if (coupons != null) {
            return coupons.stream()
                    .map(coupon -> new BffOrderCouponView(coupon.couponNo(), coupon.couponName(), coupon.displayName()))
                    .toList();
        }
        if (fallbackCouponNos == null) {
            return null;
        }
        return fallbackCouponNos.stream()
                .map(couponNo -> new BffOrderCouponView(couponNo, null, couponNo))
                .toList();
    }

    private static List<BffOrderRejectedCouponView> mapRejectedCoupons(List<OrderRejectedCouponView> rejectedCoupons) {
        if (rejectedCoupons == null) {
            return null;
        }
        return rejectedCoupons.stream()
                .map(coupon -> new BffOrderRejectedCouponView(
                        coupon.couponNo(),
                        coupon.reason(),
                        coupon.unavailableReason(),
                        coupon.status()
                ))
                .toList();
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
