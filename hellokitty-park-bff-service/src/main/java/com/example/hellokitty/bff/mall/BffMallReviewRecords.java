package com.example.hellokitty.bff.mall;

import java.util.List;

/**
 * 小程序商城评价 BFF 契约。
 */
public final class BffMallReviewRecords {

    private BffMallReviewRecords() {
    }

    public record MallReviewItem(
            String reviewId,
            String itemId,
            String userName,
            String avatarUrl,
            Integer rating,
            List<String> tags,
            String content,
            List<String> imageUrls,
            boolean anonymous,
            String createdAt
    ) {
    }

    public record MallReviewsData(
            List<MallReviewItem> items,
            long totalCount
    ) {
    }

    public record MemberReviewLookupItem(
            String orderNo,
            String itemId,
            String reviewId,
            String reviewStatus
    ) {
    }

    public record MemberReviewLookupData(
            List<MemberReviewLookupItem> items
    ) {
    }
}
