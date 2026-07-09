package com.example.hellokitty.bff.mall;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 小程序商城购物车 BFF 契约。
 */
public final class BffMallCartRecords {

    private BffMallCartRecords() {
    }

    public record CartData(
            List<CartMerchantGroup> groups,
            List<CartItem> items,
            CartSummary summary,
            List<Map<String, Object>> recommendProducts,
            BigDecimal totalAmount,
            long totalAmountCent,
            int totalQuantity
    ) {
    }

    public record CartSummary(
            BigDecimal totalAmount,
            long totalAmountCent,
            int totalQuantity
    ) {
    }

    public record CartMerchantGroup(
            String id,
            String merchantName,
            List<String> promotionTags,
            List<CartItem> items
    ) {
    }

    public record CartItem(
            String id,
            String productId,
            String skuId,
            String title,
            String subtitle,
            Map<String, String> image,
            BigDecimal price,
            long priceCent,
            BigDecimal marketPrice,
            Long marketPriceCent,
            String tag,
            String salesText,
            int quantity,
            boolean checked,
            String skuText,
            String merchantName,
            List<String> promotionTags,
            String giftText,
            boolean canRefund,
            boolean canAfterSale,
            Map<String, Object> shippingRule,
            Integer stock
    ) {
    }

    public record CartCountData(
            int totalQuantity
    ) {
    }

    public record AddCartItemRequest(
            String productId,
            String spuId,
            String skuId,
            String skuText,
            Integer quantity,
            Boolean checked
    ) {
    }

    public record UpdateCartItemRequest(
            Integer quantity,
            Boolean checked
    ) {
    }
}
