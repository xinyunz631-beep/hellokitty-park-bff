package com.example.hellokitty.bff.mall;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.AddFavoriteRequest;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteItem;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoriteMutationResult;
import com.example.hellokitty.bff.mall.BffMallFavoriteRecords.FavoritesData;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 小程序商城真实收藏服务。
 */
@Service
public class BffMallFavoriteService {

    private static final Logger log = LoggerFactory.getLogger(BffMallFavoriteService.class);

    private static final String FAVORITE_PREFIX = "hellokitty:bff:mall:favorites:";

    private static final Duration FAVORITE_TTL = Duration.ofDays(180);

    private static final int MAX_FAVORITES = 200;

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_SECOND_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    private final AdminConfigClient adminConfigClient;

    public BffMallFavoriteService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            AdminConfigClient adminConfigClient
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.adminConfigClient = adminConfigClient;
    }

    public FavoritesData favorites(AuthenticatedUser user) {
        FavoriteState state = load(user);
        List<FavoriteItem> items = state.items().stream()
                .map(this::hydrate)
                .filter(Objects::nonNull)
                .toList();
        return new FavoritesData(items, items.size());
    }

    public int favoriteCount(AuthenticatedUser user) {
        return load(user).items().size();
    }

    public FavoriteMutationResult add(AuthenticatedUser user, AddFavoriteRequest request) {
        String productId = firstText(request == null ? null : request.productId());
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_FAVORITE_PRODUCT_REQUIRED", "商品不能为空");
        }
        Map<String, Object> product = availableProduct(productId);
        FavoriteEntry nextEntry = snapshot(product, OffsetDateTime.now(DEFAULT_ZONE));
        FavoriteState state = load(user);
        List<FavoriteEntry> items = new ArrayList<>();
        items.add(nextEntry);
        state.items().stream()
                .filter(item -> !normalize(productId).equals(normalize(item.productId())))
                .limit(Math.max(0, MAX_FAVORITES - 1L))
                .forEach(items::add);
        save(user, new FavoriteState(items));
        return new FavoriteMutationResult(true);
    }

    public FavoriteMutationResult delete(AuthenticatedUser user, String productId) {
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_FAVORITE_PRODUCT_REQUIRED", "商品不能为空");
        }
        FavoriteState state = load(user);
        List<FavoriteEntry> items = state.items().stream()
                .filter(item -> !normalize(productId).equals(normalize(item.productId())))
                .toList();
        boolean changed = items.size() != state.items().size();
        save(user, new FavoriteState(items));
        return new FavoriteMutationResult(false);
    }

    private FavoriteItem hydrate(FavoriteEntry entry) {
        try {
            Map<String, Object> product = requireOk(adminConfigClient.mallProduct(entry.productId()));
            if (product == null) {
                return snapshotItem(entry, true);
            }
            return toFavoriteItem(product, entry.favoritedAt(), !visibleProduct(product), entry);
        } catch (RuntimeException exception) {
            log.warn("bff.mall.favorite.product.degraded productId={} message={}", entry.productId(), exception.getMessage());
            return snapshotItem(entry, true);
        }
    }

    private FavoriteItem snapshotItem(FavoriteEntry entry, boolean invalid) {
        return new FavoriteItem(
                entry.productId(),
                firstText(entry.title(), entry.productId(), "商品"),
                firstText(entry.subtitle(), ""),
                Map.of(
                        "src", firstText(entry.imageUrl(), ""),
                        "alt", firstText(entry.title(), entry.productId(), "商品")
                ),
                yuan(entry.priceCent()),
                entry.marketPriceCent() == null ? null : yuan(entry.marketPriceCent()),
                entry.tag(),
                entry.salesText(),
                invalid,
                entry.favoritedAt()
        );
    }

    private FavoriteEntry snapshot(Map<String, Object> product, OffsetDateTime now) {
        return new FavoriteEntry(
                productId(product),
                firstText(text(product.get("title")), text(product.get("productName")), text(product.get("name")), "商品"),
                firstText(text(product.get("subtitle")), text(product.get("sellingPoint")), ""),
                firstText(text(product.get("mainImageUrl")), firstImageUrl(product), ""),
                firstNumber(number(product.get("minPrice")), 0L),
                firstNumber(number(product.get("marketMinPrice")), number(product.get("marketPrice"))),
                firstListValue(product.get("tags")),
                text(product.get("salesText")),
                formatTime(now)
        );
    }

    private FavoriteItem toFavoriteItem(
            Map<String, Object> product,
            String favoritedAt,
            boolean invalid,
            FavoriteEntry snapshot
    ) {
        String title = firstText(text(product.get("title")), text(product.get("productName")), text(product.get("name")), snapshot.title(), snapshot.productId(), "商品");
        String subtitle = firstText(text(product.get("subtitle")), text(product.get("sellingPoint")), snapshot.subtitle(), "");
        String imageUrl = firstText(text(product.get("mainImageUrl")), firstImageUrl(product), snapshot.imageUrl(), "");
        Long priceCent = firstNumber(number(product.get("minPrice")), snapshot.priceCent(), 0L);
        Long marketPriceCent = firstNumber(number(product.get("marketMinPrice")), number(product.get("marketPrice")), snapshot.marketPriceCent());
        return new FavoriteItem(
                productId(product),
                title,
                subtitle,
                Map.of("src", imageUrl, "alt", title),
                yuan(priceCent),
                marketPriceCent == null ? null : yuan(marketPriceCent),
                firstText(firstListValue(product.get("tags")), snapshot.tag()),
                firstText(text(product.get("salesText")), snapshot.salesText()),
                invalid,
                favoritedAt
        );
    }

    private Map<String, Object> availableProduct(String productId) {
        Map<String, Object> data = requireOk(adminConfigClient.mallProduct(productId));
        if (data == null || !visibleProduct(data)) {
            throw new BizException("BFF_MALL_FAVORITE_PRODUCT_NOT_AVAILABLE", "商城商品未发布、未在售或未开放小程序渠道");
        }
        return new LinkedHashMap<>(data);
    }

    private <T> T requireOk(ApiResponse<T> response) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_MALL_FAVORITE_SOURCE_UNAVAILABLE", response == null ? "admin-config 服务无响应" : response.message());
        }
        return response.data();
    }

    private FavoriteState load(AuthenticatedUser user) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(favoriteKey(user));
        } catch (RuntimeException exception) {
            throw new BizException("BFF_MALL_FAVORITE_STORE_UNAVAILABLE", "商城收藏存储不可用");
        }
        if (!StringUtils.hasText(value)) {
            return new FavoriteState(List.of());
        }
        try {
            FavoriteState state = objectMapper.readValue(value, FavoriteState.class);
            return new FavoriteState(state == null || state.items() == null ? List.of() : deduplicate(state.items()));
        } catch (JacksonException exception) {
            throw new BizException("BFF_MALL_FAVORITE_READ_FAILED", "读取商城收藏失败");
        }
    }

    private void save(AuthenticatedUser user, FavoriteState state) {
        try {
            if (state.items().isEmpty()) {
                redisTemplate.delete(favoriteKey(user));
            } else {
                redisTemplate.opsForValue().set(favoriteKey(user), objectMapper.writeValueAsString(state), FAVORITE_TTL);
            }
        } catch (JacksonException exception) {
            throw new BizException("BFF_MALL_FAVORITE_WRITE_FAILED", "保存商城收藏失败");
        } catch (RuntimeException exception) {
            throw new BizException("BFF_MALL_FAVORITE_STORE_UNAVAILABLE", "商城收藏存储不可用");
        }
    }

    private List<FavoriteEntry> deduplicate(List<FavoriteEntry> items) {
        Set<String> seen = new LinkedHashSet<>();
        List<FavoriteEntry> result = new ArrayList<>();
        for (FavoriteEntry item : items) {
            if (item == null || !StringUtils.hasText(item.productId())) {
                continue;
            }
            String key = normalize(item.productId());
            if (!seen.add(key)) {
                continue;
            }
            result.add(item);
            if (result.size() >= MAX_FAVORITES) {
                break;
            }
        }
        return result;
    }

    private String favoriteKey(AuthenticatedUser user) {
        if (user == null || !StringUtils.hasText(user.externalUserId())) {
            throw new BizException("BFF_MALL_FAVORITE_USER_REQUIRED", "缺少当前用户");
        }
        return FAVORITE_PREFIX + sha256(user.platform() + "|" + user.appId() + "|" + user.externalUserId());
    }

    private boolean visibleProduct(Map<String, Object> product) {
        return status(product.get("publishStatus"), "published")
                && status(product.get("saleStatus"), "onSale")
                && hasMiniProgramChannel(product.get("channels"));
    }

    private boolean status(Object value, String expected) {
        return normalize(expected).equals(normalize(text(value)));
    }

    private boolean hasMiniProgramChannel(Object value) {
        return listValue(value).stream().map(this::normalize).anyMatch("miniprogram"::equals);
    }

    private String productId(Map<String, Object> product) {
        return firstText(text(product.get("spuId")), text(product.get("productCode")), text(product.get("id")));
    }

    private String firstImageUrl(Map<String, Object> product) {
        return firstImageUrl(product.get("galleryImages"), product.get("detailImages"));
    }

    private String firstImageUrl(Object... values) {
        for (Object value : values) {
            for (Map<String, Object> item : mapList(value)) {
                String url = firstText(text(item.get("url")), text(item.get("src")), text(item.get("imageUrl")));
                if (StringUtils.hasText(url)) {
                    return url;
                }
            }
        }
        return "";
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> row = new LinkedHashMap<>();
                map.forEach((key, data) -> row.put(String.valueOf(key), data));
                rows.add(row);
            }
        }
        return rows;
    }

    private List<String> listValue(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(this::text)
                    .filter(StringUtils::hasText)
                    .map(String::trim)
                    .toList();
        }
        return List.of();
    }

    private String firstListValue(Object value) {
        return listValue(value).stream().findFirst().orElse("");
    }

    private Long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            try {
                return new BigDecimal(text.trim()).longValue();
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private Long firstNumber(Long... values) {
        for (Long value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private BigDecimal yuan(Long amountCent) {
        if (amountCent == null) {
            return null;
        }
        return BigDecimal.valueOf(amountCent, 2).setScale(2, RoundingMode.HALF_UP);
    }

    private String formatTime(OffsetDateTime value) {
        return value == null ? null : value.atZoneSameInstant(DEFAULT_ZONE).format(API_SECOND_TIME_FORMATTER);
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(digest.length * 2);
            for (byte item : digest) {
                builder.append(String.format("%02x", item));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("BFF_MALL_FAVORITE_HASH_FAILED", "生成收藏摘要失败");
        }
    }

    private record FavoriteState(
            List<FavoriteEntry> items
    ) {
    }

    private record FavoriteEntry(
            String productId,
            String title,
            String subtitle,
            String imageUrl,
            Long priceCent,
            Long marketPriceCent,
            String tag,
            String salesText,
            String favoritedAt
    ) {
    }
}
