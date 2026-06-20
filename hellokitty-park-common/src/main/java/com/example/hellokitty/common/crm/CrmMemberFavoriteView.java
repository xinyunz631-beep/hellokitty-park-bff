package com.example.hellokitty.common.crm;

import java.time.OffsetDateTime;

/**
 * 当前会员的商品收藏记录。
 */
public record CrmMemberFavoriteView(
        String favoriteNo,
        String memberNo,
        String productId,
        String productTitle,
        String productImageUrl,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
