package com.example.hellokitty.bff.order;

import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.promotion.OrderCouponFactView;
import com.example.hellokitty.common.promotion.OrderRejectedCouponView;
import com.example.hellokitty.common.promotion.PromotionOrderCouponFactsView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Maps internal order-service DTOs to front-facing BFF DTOs.
 */
public final class BffOrderViews {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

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
        List<Map<String, Object>> slimItems = slimPackageItems(packageItemsOf(sanitizedView.packageDetail()));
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
                compactDuplicateVoucherImages(sanitizedView.ticketVouchers()),
                sanitizedView.annualCards(),
                sanitizedView.paidAt(),
                sanitizedView.payExpireAt(),
                sanitizedView.createdAt(),
                sanitizedView.updatedAt(),
                sanitizedView.orderType(),
                sanitizedView.parentOrderNo(),
                sanitizedView.qrDisplayStatus(),
                slimListPackageDetail(sanitizedView.packageDetail(), slimItems),
                slimItems,
                sanitizedView.packageItemCount(),
                sanitizedView.packageFulfilledCount()
        );
    }

    private static String frontOrderStatus(OrderView view) {
        String orderStatus = firstText(view.orderStatus()).toUpperCase(Locale.ROOT);
        String terminalStatusText = terminalRefundStatusText(orderStatus);
        if (!terminalStatusText.isBlank()) {
            return terminalStatusText;
        }
        Map<String, String> context = view.context();
        String status = firstText(
                context == null ? null : context.get("aftersaleStatus"),
                context == null ? null : context.get("refundApplyStatus"),
                context == null ? null : context.get("aftersaleStatusRaw"),
                context == null ? null : context.get("refundApplyStatusRaw")
        );
        String activeStatusText = activeAftersaleStatusText(status);
        if (!activeStatusText.isBlank()) {
            return activeStatusText;
        }
        String refundStatusText = refundOrderStatusText(orderStatus);
        if (!refundStatusText.isBlank()) {
            return refundStatusText;
        }
        String visitExpiredStatus = ticketVisitExpiredStatusText(view, orderStatus);
        if (!visitExpiredStatus.isBlank()) {
            return visitExpiredStatus;
        }
        return view.orderStatus();
    }

    private static String ticketVisitExpiredStatusText(OrderView view, String orderStatus) {
        if (!"TICKET".equalsIgnoreCase(firstText(view.sceneType()))) {
            return "";
        }
        if (!List.of("PAID", "WAIT_USE", "FULFILLING", "PART_USED", "PARTIALLY_USED", "PARTIALLYUSED").contains(orderStatus)) {
            return "";
        }
        String visitDate = resolveTicketVisitDate(view);
        if (visitDate.length() < 10) {
            return "";
        }
        LocalDate visit = LocalDate.parse(visitDate.substring(0, 10));
        // 游玩日当天和次日都有效，与套餐券、本地快速通一致；次日结束后才显示已失效。
        if (!LocalDate.now(SHANGHAI).isAfter(visit.plusDays(1))) {
            return "";
        }
        return "已失效";
    }

    private static String resolveTicketVisitDate(OrderView view) {
        if (view.items() != null) {
            for (OrderItemView item : view.items()) {
                if (item.attributes() == null) {
                    continue;
                }
                String visitDate = firstText(item.attributes().get("visitDate"), item.attributes().get("playDate"));
                if (!visitDate.isBlank()) {
                    return visitDate;
                }
            }
        }
        Map<String, String> context = view.context();
        return firstText(context == null ? null : context.get("visitDate"), context == null ? null : context.get("playDate"));
    }

    private static String terminalRefundStatusText(String status) {
        return switch (status) {
            case "REFUNDED" -> "已退款";
            case "PART_REFUNDED" -> "部分退款";
            case "CANCELED", "CANCELLED" -> "已取消";
            case "CLOSED" -> "已关闭";
            default -> "";
        };
    }

    private static String activeAftersaleStatusText(String status) {
        String normalized = firstText(status).replace("-", "_").toLowerCase(Locale.ROOT);
        if ("pending_review".equals(normalized) || "pendingreview".equals(normalized)) {
            return "退款申请中";
        }
        if ("processing".equals(normalized) || "approved".equals(normalized)) {
            return "退款处理中";
        }
        return "";
    }

    private static String refundOrderStatusText(String status) {
        return switch (status) {
            case "REFUND_REQUESTED" -> "退款申请中";
            case "REFUNDING", "AFTER_SALE" -> "退款处理中";
            default -> "";
        };
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> packageItemsOf(Map<String, Object> packageDetail) {
        if (packageDetail == null || packageDetail.isEmpty()) {
            return null;
        }
        Object raw = packageDetail.get("packageItems");
        if (!(raw instanceof List<?>)) {
            raw = packageDetail.get("items");
        }
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return null;
        }
        return (List<Map<String, Object>>) raw;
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
        return views.stream().map(BffOrderViews::listOrder).toList();
    }

    private static final Set<String> LIST_IMAGE_KEYS = Set.of(
            "codeImage", "qrImage", "img", "qrCodeUrl"
    );

    private static BffOrderView listOrder(OrderView view) {
        BffOrderView mapped = order(view);
        if (mapped == null) {
            return null;
        }
        List<Map<String, Object>> slimItems = slimPackageItems(mapped.packageItems());
        return new BffOrderView(
                mapped.orderNo(),
                mapped.sceneType(),
                mapped.orderStatus(),
                mapped.paymentChannel(),
                mapped.channel(),
                mapped.originalAmountCent(),
                mapped.freightAmountCent(),
                mapped.discountAmountCent(),
                mapped.freightDiscountCent(),
                mapped.payableAmountCent(),
                mapped.quoteSnapshotNo(),
                mapped.promotionSnapshotNo(),
                mapped.payNo(),
                mapped.paymentStatus(),
                mapped.selectedCouponNos(),
                mapped.appliedCouponNos(),
                mapped.lockedCouponNos(),
                mapped.releasedCouponNos(),
                mapped.refundReturnedCouponNos(),
                mapped.selectedCoupons(),
                mapped.appliedCoupons(),
                mapped.lockedCoupons(),
                mapped.releasedCoupons(),
                mapped.refundReturnedCoupons(),
                mapped.rejectedCoupons(),
                mapped.contactName(),
                mapped.contactPhone(),
                mapped.remark(),
                mapped.context(),
                mapped.items(),
                List.of(),
                List.of(),
                mapped.paidAt(),
                mapped.payExpireAt(),
                mapped.createdAt(),
                mapped.updatedAt(),
                mapped.orderType(),
                mapped.parentOrderNo(),
                mapped.qrDisplayStatus(),
                slimListPackageDetail(mapped.packageDetail(), slimItems),
                slimItems,
                mapped.packageItemCount(),
                mapped.packageFulfilledCount()
        );
    }

    private static Map<String, Object> slimListPackageDetail(
            Map<String, Object> packageDetail,
            List<Map<String, Object>> slimItems
    ) {
        if (packageDetail == null || packageDetail.isEmpty()) {
            return packageDetail;
        }
        Map<String, Object> slim = new LinkedHashMap<>();
        copyIfPresent(slim, packageDetail, "pseudoSubOrder");
        copyIfPresent(slim, packageDetail, "productCode");
        copyIfPresent(slim, packageDetail, "productTitle");
        copyIfPresent(slim, packageDetail, "allFulfilled");
        copyIfPresent(slim, packageDetail, "qrDisplayStatus");
        if (slimItems != null) {
            slim.put("items", slimItems);
            slim.put("packageItems", slimItems);
        }
        return slim;
    }

    private static void copyIfPresent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    private static List<Map<String, Object>> compactDuplicateVoucherImages(List<Map<String, Object>> vouchers) {
        if (vouchers == null) {
            return null;
        }
        List<Map<String, Object>> compacted = new ArrayList<>();
        for (Map<String, Object> voucher : vouchers) {
            if (voucher == null) {
                compacted.add(null);
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>(voucher);
            Object codeImage = copy.get("codeImage");
            Object qrImage = copy.get("qrImage");
            if (codeImage != null && codeImage.equals(qrImage)) {
                copy.remove("qrImage");
            }
            compacted.add(copy);
        }
        return compacted;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> slimPackageItems(List<Map<String, Object>> items) {
        if (items == null) {
            return null;
        }
        List<Map<String, Object>> slimItems = new ArrayList<>();
        for (Map<String, Object> item : items) {
            slimItems.add(stripListImages(item));
        }
        return slimItems;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> stripListImages(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        Map<String, Object> slim = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            if (LIST_IMAGE_KEYS.contains(key)
                    || "ticketVouchers".equals(key)
                    || "tickets".equals(key)
                    || "product".equals(key)
                    || "notice".equals(key)) {
                continue;
            }
            Object value = entry.getValue();
            if ("qr".equals(key) && value instanceof Map<?, ?> qr) {
                slim.put(key, stripListImages((Map<String, Object>) qr));
                continue;
            }
            slim.put(key, value);
        }
        return slim;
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
