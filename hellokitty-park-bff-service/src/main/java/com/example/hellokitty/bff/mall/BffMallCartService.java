package com.example.hellokitty.bff.mall;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.mall.BffMallCartRecords.AddCartItemRequest;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartCountData;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartData;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartItem;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartMerchantGroup;
import com.example.hellokitty.bff.mall.BffMallCartRecords.CartSummary;
import com.example.hellokitty.bff.mall.BffMallCartRecords.UpdateCartItemRequest;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 小程序商城购物车服务。
 */
@Service
public class BffMallCartService {

    private static final Logger log = LoggerFactory.getLogger(BffMallCartService.class);

    private static final String CART_PREFIX = "hellokitty:bff:mall:cart:";

    private static final Duration CART_TTL = Duration.ofDays(90);

    private static final int SOURCE_SIZE = 500;

    private static final int MAX_ITEM_QUANTITY = 99;

    private static final String DEFAULT_MERCHANT_NAME = "Hello Kitty 官方商城";

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    private final AdminConfigClient adminConfigClient;

    public BffMallCartService(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            AdminConfigClient adminConfigClient
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.adminConfigClient = adminConfigClient;
    }

    public CartData cart(AuthenticatedUser user) {
        return hydrate(load(user));
    }

    public CartCountData count(AuthenticatedUser user) {
        return new CartCountData(load(user).items().stream().mapToInt(CartLine::quantity).sum());
    }

    public CartData add(AuthenticatedUser user, AddCartItemRequest request) {
        String productId = firstText(request == null ? null : request.productId(), request == null ? null : request.spuId());
        if (!StringUtils.hasText(productId)) {
            throw new BizException("BFF_MALL_CART_PRODUCT_REQUIRED", "商品不能为空");
        }
        int quantity = normalizeQuantity(request == null ? null : request.quantity(), 1);
        Map<String, Object> product = availableProduct(productId);
        SkuSnapshot sku = resolveSku(product, request == null ? null : request.skuId(), request == null ? null : request.skuText());
        assertEnoughStock(sku.stock(), quantity);

        CartState state = load(user);
        String lineId = lineId(productId(product), sku.skuId(), sku.skuText());
        List<CartLine> lines = new ArrayList<>();
        boolean merged = false;
        for (CartLine line : state.items()) {
            if (line.id().equals(lineId)) {
                int nextQuantity = Math.min(MAX_ITEM_QUANTITY, line.quantity() + quantity);
                assertEnoughStock(sku.stock(), nextQuantity);
                lines.add(new CartLine(
                        line.id(),
                        productId(product),
                        sku.skuId(),
                        sku.skuText(),
                        nextQuantity,
                        true
                ));
                merged = true;
            } else {
                lines.add(line);
            }
        }
        if (!merged) {
            lines.add(0, new CartLine(
                    lineId,
                    productId(product),
                    sku.skuId(),
                    sku.skuText(),
                    quantity,
                    !Boolean.FALSE.equals(request == null ? null : request.checked())
            ));
        }
        save(user, new CartState(lines));
        return hydrate(new CartState(lines));
    }

    public CartData update(AuthenticatedUser user, String itemId, UpdateCartItemRequest request) {
        if (!StringUtils.hasText(itemId)) {
            throw new BizException("BFF_MALL_CART_ITEM_REQUIRED", "购物车项不能为空");
        }
        CartState state = load(user);
        List<CartLine> lines = new ArrayList<>();
        boolean found = false;
        for (CartLine line : state.items()) {
            if (!line.id().equals(itemId)) {
                lines.add(line);
                continue;
            }
            found = true;
            Integer requestedQuantity = request == null ? null : request.quantity();
            int nextQuantity = requestedQuantity == null ? line.quantity() : normalizeQuantity(requestedQuantity, line.quantity());
            if (requestedQuantity != null && requestedQuantity <= 0) {
                continue;
            }
            SkuSnapshot sku = resolveSku(availableProduct(line.productId()), line.skuId(), line.skuText());
            assertEnoughStock(sku.stock(), nextQuantity);
            lines.add(new CartLine(
                    line.id(),
                    line.productId(),
                    line.skuId(),
                    line.skuText(),
                    nextQuantity,
                    request == null || request.checked() == null ? line.checked() : request.checked()
            ));
        }
        if (!found) {
            throw new BizException("BFF_MALL_CART_ITEM_NOT_FOUND", "购物车项不存在");
        }
        CartState next = new CartState(lines);
        save(user, next);
        return hydrate(next);
    }

    public CartData delete(AuthenticatedUser user, String itemId) {
        if (!StringUtils.hasText(itemId)) {
            throw new BizException("BFF_MALL_CART_ITEM_REQUIRED", "购物车项不能为空");
        }
        CartState state = load(user);
        List<CartLine> lines = state.items().stream()
                .filter(line -> !line.id().equals(itemId))
                .toList();
        if (lines.size() == state.items().size()) {
            throw new BizException("BFF_MALL_CART_ITEM_NOT_FOUND", "购物车项不存在");
        }
        CartState next = new CartState(lines);
        save(user, next);
        return hydrate(next);
    }

    private CartData hydrate(CartState state) {
        List<CartItem> items = state.items().stream()
                .map(this::hydrateLine)
                .filter(Objects::nonNull)
                .toList();
        Map<String, List<CartItem>> grouped = items.stream().collect(Collectors.groupingBy(
                item -> firstText(item.merchantName(), DEFAULT_MERCHANT_NAME),
                LinkedHashMap::new,
                Collectors.toList()
        ));
        List<CartMerchantGroup> groups = grouped.entrySet().stream()
                .map(entry -> new CartMerchantGroup(
                        groupId(entry.getKey()),
                        entry.getKey(),
                        promotionTags(entry.getValue()),
                        entry.getValue()
                ))
                .toList();
        long totalAmountCent = items.stream()
                .filter(CartItem::checked)
                .mapToLong(item -> item.priceCent() * item.quantity())
                .sum();
        int totalQuantity = items.stream().mapToInt(CartItem::quantity).sum();
        return new CartData(
                groups,
                items,
                new CartSummary(yuan(totalAmountCent), totalAmountCent, totalQuantity),
                recommendProducts(),
                yuan(totalAmountCent),
                totalAmountCent,
                totalQuantity
        );
    }

    private CartItem hydrateLine(CartLine line) {
        Map<String, Object> product;
        try {
            product = availableProduct(line.productId());
        } catch (RuntimeException exception) {
            log.warn("bff.mall.cart.product.degraded productId={} message={}", line.productId(), exception.getMessage());
            return null;
        }
        SkuSnapshot sku;
        try {
            sku = resolveSku(product, line.skuId(), line.skuText());
        } catch (RuntimeException exception) {
            log.warn("bff.mall.cart.sku.degraded productId={} skuId={} message={}", line.productId(), line.skuId(), exception.getMessage());
            return null;
        }
        return toCartItem(product, line, sku);
    }

    private CartItem toCartItem(Map<String, Object> product, CartLine line, SkuSnapshot sku) {
        String title = firstText(text(product.get("title")), text(product.get("productName")), text(product.get("name")));
        String subtitle = firstText(text(product.get("subtitle")), text(product.get("sellingPoint")), sku.skuText());
        String merchantName = firstText(text(product.get("merchantName")), text(product.get("shopName")), text(product.get("brandName")), DEFAULT_MERCHANT_NAME);
        String imageUrl = firstText(sku.imageUrl(), text(product.get("mainImageUrl")), firstImageUrl(product));
        Long marketPriceCent = firstNumber(sku.marketPrice(), number(product.get("marketMinPrice")), number(product.get("marketPrice")));
        return new CartItem(
                line.id(),
                productId(product),
                sku.skuId(),
                title,
                subtitle,
                Map.of("src", imageUrl, "alt", title),
                yuan(sku.price()),
                sku.price(),
                marketPriceCent == null ? null : yuan(marketPriceCent),
                marketPriceCent,
                firstListValue(product.get("tags")),
                text(product.get("salesText")),
                line.quantity(),
                line.checked(),
                firstText(sku.skuText(), "默认规格"),
                merchantName,
                promotionTags(product),
                sku.giftText(),
                booleanValue(product.get("canRefund"), true),
                booleanValue(product.get("canAfterSale"), true),
                mapValue(product.get("shippingRule")),
                sku.stock()
        );
    }

    private Map<String, Object> availableProduct(String productId) {
        Map<String, Object> data = requireOk(adminConfigClient.mallProduct(productId));
        if (data == null || !visibleProduct(data)) {
            throw new BizException("BFF_MALL_PRODUCT_NOT_AVAILABLE", "商城商品未发布、未在售或未开放小程序渠道");
        }
        return new LinkedHashMap<>(data);
    }

    private SkuSnapshot resolveSku(Map<String, Object> product, String requestedSkuId, String requestedSkuText) {
        List<Map<String, Object>> skus = mapList(product.get("skus"));
        if (skus.isEmpty()) {
            long price = firstNumber(number(product.get("minPrice")), 0L);
            Long marketPrice = firstNumber(number(product.get("marketMinPrice")), number(product.get("marketPrice")));
            return new SkuSnapshot(
                    firstText(requestedSkuId, ""),
                    firstText(requestedSkuText, "默认规格"),
                    price,
                    marketPrice,
                    null,
                    text(product.get("mainImageUrl")),
                    null
            );
        }

        Map<String, Object> selected = selectSku(skus, requestedSkuId, requestedSkuText);
        if (selected == null) {
            throw new BizException("BFF_MALL_SKU_NOT_AVAILABLE", "商品规格不可用");
        }
        if (!visibleSku(selected)) {
            throw new BizException("BFF_MALL_SKU_NOT_AVAILABLE", "商品规格已下架或库存不足");
        }
        return new SkuSnapshot(
                text(selected.get("skuId")),
                firstText(text(selected.get("skuText")), requestedSkuText, "默认规格"),
                firstNumber(number(selected.get("price")), number(product.get("minPrice")), 0L),
                firstNumber(number(selected.get("marketPrice")), number(product.get("marketMinPrice")), number(product.get("marketPrice"))),
                integer(selected.get("stock")),
                text(selected.get("imageUrl")),
                text(selected.get("giftText"))
        );
    }

    private Map<String, Object> selectSku(List<Map<String, Object>> skus, String requestedSkuId, String requestedSkuText) {
        if (StringUtils.hasText(requestedSkuId)) {
            String normalized = normalize(requestedSkuId);
            return skus.stream()
                    .filter(sku -> normalized.equals(normalize(text(sku.get("skuId"))))
                            || normalized.equals(normalize(text(sku.get("skuCode"))))
                            || normalized.equals(normalize(text(sku.get("id")))))
                    .findFirst()
                    .orElse(null);
        }
        if (StringUtils.hasText(requestedSkuText)) {
            String normalized = normalize(requestedSkuText);
            return skus.stream()
                    .filter(sku -> normalized.equals(normalize(text(sku.get("skuText")))))
                    .findFirst()
                    .orElse(null);
        }
        return skus.stream()
                .filter(this::visibleSku)
                .min(Comparator.comparing(sku -> firstNumber(number(sku.get("price")), Long.MAX_VALUE)))
                .orElse(null);
    }

    private List<Map<String, Object>> recommendProducts() {
        try {
            return sourceList(adminConfigClient.mallProducts(null, "published", "onSale", null, null, 1, SOURCE_SIZE)).stream()
                    .filter(this::visibleProduct)
                    .limit(12)
                    .map(this::summaryProduct)
                    .toList();
        } catch (RuntimeException exception) {
            log.warn("bff.mall.cart.recommendations.degraded message={}", exception.getMessage());
            return List.of();
        }
    }

    private Map<String, Object> summaryProduct(Map<String, Object> product) {
        String title = firstText(text(product.get("title")), text(product.get("productName")), text(product.get("name")));
        long priceCent = firstNumber(number(product.get("minPrice")), 0L);
        Long marketPriceCent = firstNumber(number(product.get("marketMinPrice")), number(product.get("marketPrice")));
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("id", productId(product));
        summary.put("title", title);
        summary.put("subtitle", text(product.get("subtitle")));
        summary.put("image", Map.of("src", firstText(text(product.get("mainImageUrl")), firstImageUrl(product)), "alt", title));
        summary.put("price", yuan(priceCent));
        summary.put("priceCent", priceCent);
        summary.put("marketPrice", marketPriceCent == null ? null : yuan(marketPriceCent));
        summary.put("marketPriceCent", marketPriceCent);
        summary.put("tag", firstListValue(product.get("tags")));
        summary.put("salesText", text(product.get("salesText")));
        return summary;
    }

    private List<Map<String, Object>> sourceList(ApiResponse<PageResult<Map<String, Object>>> response) {
        PageResult<Map<String, Object>> page = requireOk(response);
        if (page == null || page.list() == null) {
            return List.of();
        }
        return page.list().stream()
                .<Map<String, Object>>map(LinkedHashMap::new)
                .toList();
    }

    private <T> T requireOk(ApiResponse<T> response) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_MALL_SOURCE_UNAVAILABLE", response == null ? "admin-config 服务无响应" : response.message());
        }
        return response.data();
    }

    private CartState load(AuthenticatedUser user) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(cartKey(user));
        } catch (RuntimeException exception) {
            throw new BizException("BFF_MALL_CART_STORE_UNAVAILABLE", "商城购物车存储不可用");
        }
        if (!StringUtils.hasText(value)) {
            return new CartState(List.of());
        }
        try {
            CartState state = objectMapper.readValue(value, CartState.class);
            return new CartState(state == null || state.items() == null ? List.of() : state.items());
        } catch (JacksonException exception) {
            throw new BizException("BFF_MALL_CART_READ_FAILED", "读取商城购物车失败");
        }
    }

    private void save(AuthenticatedUser user, CartState state) {
        try {
            if (state.items().isEmpty()) {
                redisTemplate.delete(cartKey(user));
            } else {
                redisTemplate.opsForValue().set(cartKey(user), objectMapper.writeValueAsString(state), CART_TTL);
            }
        } catch (JacksonException exception) {
            throw new BizException("BFF_MALL_CART_WRITE_FAILED", "保存商城购物车失败");
        } catch (RuntimeException exception) {
            throw new BizException("BFF_MALL_CART_STORE_UNAVAILABLE", "商城购物车存储不可用");
        }
    }

    private String cartKey(AuthenticatedUser user) {
        if (user == null || !StringUtils.hasText(user.externalUserId())) {
            throw new BizException("BFF_MALL_CART_USER_REQUIRED", "缺少当前用户");
        }
        return CART_PREFIX + sha256(user.platform() + "|" + user.appId() + "|" + user.externalUserId());
    }

    private String productId(Map<String, Object> product) {
        return firstText(text(product.get("spuId")), text(product.get("productCode")), text(product.get("id")));
    }

    private boolean visibleProduct(Map<String, Object> product) {
        return status(product.get("publishStatus"), "published")
                && status(product.get("saleStatus"), "onSale")
                && hasMiniProgramChannel(product.get("channels"));
    }

    private boolean visibleSku(Map<String, Object> sku) {
        return (!StringUtils.hasText(text(sku.get("saleStatus"))) || status(sku.get("saleStatus"), "onSale"))
                && firstNumber(number(sku.get("stock")), 0L) > 0;
    }

    private void assertEnoughStock(Integer stock, int quantity) {
        if (stock != null && stock < quantity) {
            throw new BizException("BFF_MALL_CART_STOCK_NOT_ENOUGH", "商品库存不足");
        }
    }

    private int normalizeQuantity(Integer quantity, int defaultValue) {
        int value = quantity == null ? defaultValue : quantity;
        if (value < 0) {
            throw new BizException("BFF_MALL_CART_QUANTITY_INVALID", "商品数量不能小于 0");
        }
        return Math.min(value, MAX_ITEM_QUANTITY);
    }

    private String lineId(String productId, String skuId, String skuText) {
        return "MCI_" + sha256(productId + "|" + firstText(skuId, "") + "|" + firstText(skuText, "")).substring(0, 20);
    }

    private String groupId(String merchantName) {
        return "merchant-" + sha256(merchantName).substring(0, 12);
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
            throw new BizException("BFF_MALL_CART_HASH_FAILED", "生成购物车摘要失败");
        }
    }

    private List<String> promotionTags(List<CartItem> items) {
        Set<String> tags = new LinkedHashSet<>();
        items.forEach(item -> tags.addAll(item.promotionTags()));
        return List.copyOf(tags);
    }

    private List<String> promotionTags(Map<String, Object> product) {
        List<String> tags = new ArrayList<>();
        String promotionText = text(product.get("promotionText"));
        if (StringUtils.hasText(promotionText)) {
            tags.add(promotionText);
        }
        tags.addAll(listValue(product.get("tags")));
        return tags.stream().filter(this::visiblePromotionTag).distinct().toList();
    }

    private boolean visiblePromotionTag(String tag) {
        String normalized = normalize(tag);
        return StringUtils.hasText(normalized)
                && !normalized.contains("mock")
                && !normalized.contains("test")
                && !tag.contains("测试")
                && !tag.contains("开发")
                && !tag.contains("本地");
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

    private Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, item) -> result.put(String.valueOf(key), item));
            return result;
        }
        return Map.of();
    }

    private List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> mapValue(item))
                .toList();
    }

    private List<String> listValue(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(this::text).filter(StringUtils::hasText).toList();
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return List.of();
        }
        return List.of(text.split(",")).stream().map(String::trim).filter(StringUtils::hasText).toList();
    }

    private String firstListValue(Object value) {
        return listValue(value).stream().findFirst().orElse("");
    }

    private boolean hasMiniProgramChannel(Object value) {
        return listValue(value).stream().map(this::normalize).anyMatch("miniprogram"::equals);
    }

    private boolean status(Object actual, String expected) {
        return normalize(text(actual)).equals(normalize(expected));
    }

    private boolean booleanValue(Object value, boolean defaultValue) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return defaultValue;
        }
        return Boolean.parseBoolean(text);
    }

    private Integer integer(Object value) {
        Long number = number(value);
        if (number == null) {
            return null;
        }
        return number > Integer.MAX_VALUE ? Integer.MAX_VALUE : number.intValue();
    }

    private Long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = text(value);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @SafeVarargs
    private final <T> T firstNumber(T... values) {
        for (T value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private BigDecimal yuan(long amountCent) {
        return BigDecimal.valueOf(amountCent, 2);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    public record CartState(
            List<CartLine> items
    ) {
    }

    public record CartLine(
            String id,
            String productId,
            String skuId,
            String skuText,
            int quantity,
            boolean checked
    ) {
    }

    private record SkuSnapshot(
            String skuId,
            String skuText,
            long price,
            Long marketPrice,
            Integer stock,
            String imageUrl,
            String giftText
    ) {
    }
}
