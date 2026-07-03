package com.example.hellokitty.bff.order;

import java.util.List;

/**
 * 小程序订单评价 BFF 契约。
 */
public final class BffOrderReviewRecords {

    private BffOrderReviewRecords() {
    }

    public record ReviewDraftData(
            String orderNo,
            String itemId,
            String productId,
            String productTitle,
            String productImageUrl,
            boolean alreadySubmitted,
            String submitTip,
            String reviewId,
            String reviewStatus,
            Integer rating,
            List<String> tags,
            String content,
            List<String> imageUrls,
            Boolean anonymous,
            String createdAt
    ) {
    }

    public record CreateOrderReviewRequest(
            String orderNo,
            String itemId,
            Integer rating,
            List<String> tags,
            String content,
            List<String> imageUrls,
            Boolean anonymous
    ) {
    }

    public record CreateOrderReviewResponse(
            String reviewId,
            String reviewStatus,
            String auditTip
    ) {
    }
}
