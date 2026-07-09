package com.example.hellokitty.bff.mall;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.client.MemberClient;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.AddFavoriteRequest;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteImage;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteItem;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteMutationResult;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoritesData;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.support.MallRuntimeSanitizer;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.crm.CrmMemberFavoriteActionRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteSaveRequest;
import com.example.hellokitty.common.crm.CrmMemberFavoriteView;
import com.example.hellokitty.common.crm.CrmMemberIdentity;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 小程序商城收藏服务。
 */
@Service
public class BffMallFavoriteService {

    private static final Logger log = LoggerFactory.getLogger(BffMallFavoriteService.class);

    private final MemberClient memberClient;

    private final OrderClient orderClient;

    public BffMallFavoriteService(MemberClient memberClient, OrderClient orderClient) {
        this.memberClient = memberClient;
        this.orderClient = orderClient;
    }

    public FavoritesData favorites(AuthenticatedUser user) {
        List<CrmMemberFavoriteView> favorites = requireOk(memberClient.favorites(identity(user)), "会员收藏服务暂不可用");
        List<FavoriteItem> items = (favorites == null ? List.<CrmMemberFavoriteView>of() : favorites).stream()
                .map(this::hydrateFavorite)
                .toList();
        return new FavoritesData(items, items.size());
    }

    public int favoriteCount(AuthenticatedUser user) {
        return favorites(user).totalCount();
    }

    public boolean isFavorited(AuthenticatedUser user, String productId) {
        if (user == null || !StringUtils.hasText(productId)) {
            return false;
        }
        try {
            List<CrmMemberFavoriteView> favorites = requireOk(memberClient.favorites(identity(user)), "会员收藏服务暂不可用");
            String normalizedProductId = normalize(productId);
            return (favorites == null ? List.<CrmMemberFavoriteView>of() : favorites).stream()
                    .map(CrmMemberFavoriteView::productId)
                    .map(this::normalize)
                    .anyMatch(normalizedProductId::equals);
        } catch (RuntimeException exception) {
            log.warn("bff.mall.favorite.state.degraded productId={} message={}", productId, exception.getMessage());
            return false;
        }
    }

    public FavoriteMutationResult add(AuthenticatedUser user, AddFavoriteRequest request) {
        String productId = firstText(request == null ? null : request.productId(), request == null ? null : request.spuId());
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_FAVORITE_PRODUCT_REQUIRED", "商品不能为空");
        }
        Map<String, Object> product = availableProduct(productId);
        String title = firstText(text(product.get("title")), text(product.get("productName")), text(product.get("name")), productId);
        String imageUrl = firstText(text(product.get("mainImageUrl")), firstImageUrl(product));
        requireOk(
                memberClient.saveFavorite(new CrmMemberFavoriteSaveRequest(identity(user), productId(product), title, imageUrl)),
                "会员收藏服务暂不可用"
        );
        return new FavoriteMutationResult(true);
    }

    public FavoriteMutationResult delete(AuthenticatedUser user, String productId) {
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_FAVORITE_PRODUCT_REQUIRED", "商品不能为空");
        }
        requireOk(
                memberClient.deleteFavorite(new CrmMemberFavoriteActionRequest(identity(user), productId.trim())),
                "会员收藏服务暂不可用"
        );
        return new FavoriteMutationResult(false);
    }

    private FavoriteItem hydrateFavorite(CrmMemberFavoriteView favorite) {
        Map<String, Object> product = loadProduct(favorite.productId());
        boolean invalid = true;
        if (product != null) {
            invalid = !visibleProduct(product);
            return new FavoriteItem(
                    productId(product),
                    firstText(text(product.get("title")), MallRuntimeSanitizer.sanitizeText(favorite.productTitle()), favorite.productId()),
                    firstText(text(product.get("subtitle")), text(product.get("sellingPoint")), firstListValue(product.get("tags"))),
                    new FavoriteImage(
                            firstText(text(product.get("mainImageUrl")), firstImageUrl(product), MallRuntimeSanitizer.sanitizeUrl(favorite.productImageUrl())),
                            firstText(text(product.get("title")), MallRuntimeSanitizer.sanitizeText(favorite.productTitle()), favorite.productId())
                    ),
                    yuan(firstNumber(number(product.get("minPrice")), null)),
                    yuan(firstNumber(number(product.get("marketMinPrice")), number(product.get("marketPrice")))),
                    firstListValue(product.get("tags")),
                    text(product.get("salesText")),
                    invalid,
                    favorite.updatedAt()
            );
        }
        return new FavoriteItem(
                favorite.productId(),
                firstText(MallRuntimeSanitizer.sanitizeText(favorite.productTitle()), favorite.productId(), "已下架商品"),
                "",
                new FavoriteImage(
                        firstText(MallRuntimeSanitizer.sanitizeUrl(favorite.productImageUrl())),
                        firstText(MallRuntimeSanitizer.sanitizeText(favorite.productTitle()), favorite.productId())
                ),
                null,
                null,
                "",
                "",
                true,
                favorite.updatedAt()
        );
    }

    private Map<String, Object> availableProduct(String productId) {
        Map<String, Object> data = requireOk(orderClient.miniProgramMallProduct(productId), "商城商品服务暂不可用");
        if (data == null || !visibleProduct(data)) {
            throw new BizException("BFF_MALL_PRODUCT_NOT_AVAILABLE", "商城商品未发布、未在售或未开放小程序渠道");
        }
        return MallRuntimeSanitizer.sanitizeMap(new LinkedHashMap<>(data));
    }

    private Map<String, Object> loadProduct(String productId) {
        try {
            Map<String, Object> data = requireOk(orderClient.miniProgramMallProduct(productId), "商城商品服务暂不可用");
            return data == null ? null : MallRuntimeSanitizer.sanitizeMap(new LinkedHashMap<>(data));
        } catch (RuntimeException exception) {
            log.warn("bff.mall.favorite.product.degraded productId={} message={}", productId, exception.getMessage());
            return null;
        }
    }

    private CrmMemberIdentity identity(AuthenticatedUser user) {
        return new CrmMemberIdentity(
                user.platform().name(),
                user.appId(),
                user.externalUserId()
        );
    }

    private <T> T requireOk(ApiResponse<T> response, String message) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_MALL_FAVORITE_SOURCE_UNAVAILABLE", response == null ? message : firstText(response.message(), message));
        }
        return response.data();
    }

    private boolean visibleProduct(Map<String, Object> row) {
        return status(row.get("publishStatus"), "published")
                && status(row.get("saleStatus"), "onSale")
                && hasMiniProgramChannel(row.get("channels"));
    }

    private boolean hasMiniProgramChannel(Object value) {
        List<String> channels = stringList(value);
        if (channels.isEmpty()) {
            return true;
        }
        return channels.stream().map(this::normalize).anyMatch("miniprogram"::equals);
    }

    private boolean status(Object value, String expected) {
        return normalize(text(value)).equals(normalize(expected));
    }

    private String productId(Map<String, Object> product) {
        return firstText(text(product.get("spuId")), text(product.get("productCode")), text(product.get("id")));
    }

    private String firstImageUrl(Map<String, Object> product) {
        List<Map<String, Object>> gallery = mapList(product.get("galleryImages"));
        if (!gallery.isEmpty()) {
            return text(gallery.getFirst().get("url"));
        }
        List<Map<String, Object>> detailImages = mapList(product.get("detailImages"));
        if (!detailImages.isEmpty()) {
            return text(detailImages.getFirst().get("url"));
        }
        return "";
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> {
                    Map<?, ?> source = (Map<?, ?>) item;
                    Map<String, Object> target = new LinkedHashMap<>();
                    source.forEach((key, val) -> target.put(String.valueOf(key), val));
                    return target;
                })
                .toList();
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(this::text)
                .filter(StringUtils::hasText)
                .toList();
    }

    private String firstListValue(Object value) {
        return stringList(value).stream().findFirst().orElse("");
    }

    private BigDecimal yuan(Long cent) {
        if (cent == null) {
            return null;
        }
        return BigDecimal.valueOf(cent, 2);
    }

    private Long firstNumber(Long... values) {
        if (values == null) {
            return null;
        }
        for (Long value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private Long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignore) {
                return null;
            }
        }
        return null;
    }

    private String firstText(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : "";
    }
}
