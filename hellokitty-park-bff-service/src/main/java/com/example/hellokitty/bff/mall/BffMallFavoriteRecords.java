package com.example.hellokitty.bff.mall;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 小程序商城收藏 BFF 契约。
 */
public final class BffMallFavoriteRecords {

    private BffMallFavoriteRecords() {
    }

    public record FavoriteImage(
            String src,
            String alt
    ) {
    }

    public record FavoriteItem(
            String id,
            String title,
            String subtitle,
            FavoriteImage image,
            BigDecimal price,
            BigDecimal marketPrice,
            String tag,
            String salesText,
            boolean invalid,
            OffsetDateTime favoritedAt
    ) {
    }

    public record FavoritesData(
            List<FavoriteItem> items,
            int totalCount
    ) {
    }

    public record FavoriteMutationResult(
            boolean favorited
    ) {
    }

    public record AddFavoriteRequest(
            String productId,
            String spuId
    ) {
    }
}
