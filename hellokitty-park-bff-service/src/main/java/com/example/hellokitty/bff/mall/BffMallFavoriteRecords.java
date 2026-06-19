package com.example.hellokitty.bff.mall;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 小程序商城收藏 BFF 契约。
 */
public final class BffMallFavoriteRecords {

    private BffMallFavoriteRecords() {
    }

    public record FavoritesData(
            List<FavoriteItem> items,
            int totalCount
    ) {
    }

    public record FavoriteItem(
            String id,
            String title,
            String subtitle,
            Map<String, String> image,
            BigDecimal price,
            BigDecimal marketPrice,
            String tag,
            String salesText,
            boolean invalid,
            String favoritedAt
    ) {
    }

    public record AddFavoriteRequest(
            String productId
    ) {
    }

    public record FavoriteMutationResult(
            boolean favorited
    ) {
    }
}
