package com.example.hellokitty.bff.controller.mall;

import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.mall.BffMallFavoriteService;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.miniapp.MiniProgramAdPageAdsResponse;
import com.example.hellokitty.common.miniapp.MiniProgramAdView;
import com.example.hellokitty.common.miniapp.MiniProgramPageSlotAdsView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 小程序商城展示 BFF。
 */
@Tag(name = "BFF 商城接口", description = "小程序商城首页、分类、商品、推荐位和赠品规则读取入口")
@RestController
@RequestMapping("/api/bff/mall")
public class BffMallController {

    private static final Logger log = LoggerFactory.getLogger(BffMallController.class);

    private static final int SOURCE_SIZE = 500;
    private static final int HOME_RECOMMENDED_PRODUCT_LIMIT = 6;
    private static final String HOME_AD_PAGE_CODE = "index";
    private static final String HOME_TOP_BANNER_SLOT_CODE = "legacy_shop_home_banner";
    private static final String HOME_SECONDARY_BANNER_SLOT_CODE = "legacy_shop_home_secondary_ad";

    private final OrderClient orderClient;
    private final MenuClient menuClient;
    private final BffMallFavoriteService bffMallFavoriteService;

    public BffMallController(OrderClient orderClient, MenuClient menuClient, BffMallFavoriteService bffMallFavoriteService) {
        this.orderClient = orderClient;
        this.menuClient = menuClient;
        this.bffMallFavoriteService = bffMallFavoriteService;
    }

    @GetMapping("/home")
    @Operation(summary = "查询商城首页", description = "聚合后台已发布且小程序可见的商城分类、推荐位、商品和赠品规则。")
    @RateLimited(resource = "bff-mall-home")
    public ApiResponse<Map<String, Object>> home() {
        log.info("bff.mall.home");
        List<Map<String, Object>> categories = visibleCategories(sourceList(
                "mall.categories.tree",
                orderClient.miniProgramMallCategoryTree(null, 1, SOURCE_SIZE)
        ));
        List<Map<String, Object>> recommendations = visibleRecommendations(sourceList(
                "mall.recommendations",
                orderClient.miniProgramMallRecommendations(null, null, 1, SOURCE_SIZE)
        ), null);
        List<Map<String, Object>> products = homeRecommendedProducts(visibleProducts(sourceList(
                "mall.products",
                orderClient.miniProgramMallProducts(null, null, null, 1, SOURCE_SIZE)
        )));
        List<Map<String, Object>> gifts = visibleGifts(sourceList(
                "mall.gifts",
                orderClient.miniProgramMallGifts(null, 1, SOURCE_SIZE)
        ));
        Map<String, List<Map<String, Object>>> adSlots = mallHomeAdSlots();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("categories", categories);
        data.put("recommendations", recommendations);
        data.put("products", products);
        data.put("gifts", gifts);
        data.put("banners", adSlots.getOrDefault(HOME_TOP_BANNER_SLOT_CODE, List.of()));
        data.put("secondaryBanners", adSlots.getOrDefault(HOME_SECONDARY_BANNER_SLOT_CODE, List.of()));
        data.put("quickEntries", List.of());
        return ApiResponse.ok(data);
    }

    @GetMapping("/categories")
    @Operation(summary = "查询商城分类", description = "只返回后台已发布且 channels 包含 miniProgram 的分类。")
    @RateLimited(resource = "bff-mall-category-list")
    public ApiResponse<PageResult<Map<String, Object>>> categories(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = resolvePage(page, current);
        int resolvedSize = resolveSize(size, pageSize);
        log.info("bff.mall.categories keyword={} page={} size={}", keyword, resolvedPage, resolvedSize);
        List<Map<String, Object>> rows = visibleCategories(sourceList(
                "mall.categories.tree",
                orderClient.miniProgramMallCategoryTree(keyword, 1, SOURCE_SIZE)
        ));
        return ApiResponse.ok(page(rows, resolvedPage, resolvedSize));
    }

    @GetMapping("/products")
    @Operation(summary = "查询商城商品列表", description = "只返回 published、onSale 且 channels 包含 miniProgram 的商品。")
    @RateLimited(resource = "bff-mall-product-list")
    public ApiResponse<PageResult<Map<String, Object>>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String recommendationId,
            @RequestParam(required = false) String couponId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = resolvePage(page, current);
        int resolvedSize = resolveSize(size, pageSize);
        log.info("bff.mall.products keyword={} categoryId={} recommendationId={} couponId={} sort={} page={} size={}",
                keyword, categoryId, recommendationId, couponId, sort, resolvedPage, resolvedSize);
        Set<String> recommendationProductIds = linkedProductIds(recommendationId);
        List<Map<String, Object>> rows = visibleProducts(sourceList(
                "mall.products",
                orderClient.miniProgramMallProducts(keyword, categoryId, null, 1, SOURCE_SIZE)
        )).stream()
                .filter(row -> matchesList(row.get("categoryIds"), categoryId))
                .filter(row -> recommendationProductIds.isEmpty() || matchesProductIdentity(row, recommendationProductIds))
                .filter(row -> matchesList(row.get("couponIds"), couponId))
                .toList();
        List<Map<String, Object>> sorted = sortProducts(rows, sort);
        return ApiResponse.ok(page(sorted, resolvedPage, resolvedSize));
    }

    @GetMapping("/products/{spuId}")
    @Operation(summary = "查询商城商品详情", description = "仅允许读取后台已发布、在售且小程序可见的商品。")
    @RateLimited(resource = "bff-mall-product-detail")
    public ApiResponse<Map<String, Object>> product(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable String spuId
    ) {
        log.info("bff.mall.product spuId={}", spuId);
        Map<String, Object> data = requireOk(orderClient.miniProgramMallProduct(spuId));
        if (!visibleProduct(data)) {
            throw new BizException("BFF_MALL_PRODUCT_NOT_AVAILABLE", "商城商品未发布、未在售或未开放小程序渠道");
        }
        Map<String, Object> result = copy(data);
        result.put("favorited", bffMallFavoriteService.isFavorited(user, productIdentity(result, spuId)));
        return ApiResponse.ok(result);
    }

    @GetMapping("/recommendations")
    @Operation(summary = "查询商城推荐位", description = "按 placement 返回小程序可见推荐位。")
    @RateLimited(resource = "bff-mall-recommendation-list")
    public ApiResponse<PageResult<Map<String, Object>>> recommendations(
            @RequestParam(required = false) String placement,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = resolvePage(page, current);
        int resolvedSize = resolveSize(size, pageSize);
        log.info("bff.mall.recommendations placement={} keyword={} page={} size={}", placement, keyword, resolvedPage, resolvedSize);
        List<Map<String, Object>> rows = visibleRecommendations(sourceList(
                "mall.recommendations",
                orderClient.miniProgramMallRecommendations(keyword, placement, 1, SOURCE_SIZE)
        ), placement);
        return ApiResponse.ok(page(rows, resolvedPage, resolvedSize));
    }

    @GetMapping("/gifts/available")
    @Operation(summary = "查询可用赠品规则", description = "根据订单金额、商品和件数返回小程序可见的真实赠品规则。")
    @RateLimited(resource = "bff-mall-gift-available")
    public ApiResponse<PageResult<Map<String, Object>>> availableGifts(
            @RequestParam(defaultValue = "0") long orderAmountCent,
            @RequestParam(required = false) List<String> itemIds,
            @RequestParam(required = false) List<String> skuIds,
            @RequestParam(defaultValue = "0") int quantity,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = resolvePage(page, current);
        int resolvedSize = resolveSize(size, pageSize);
        log.info("bff.mall.gifts.available amount={} itemIds={} skuIds={} quantity={} page={} size={}",
                orderAmountCent, itemIds, skuIds, quantity, resolvedPage, resolvedSize);
        Set<String> productIds = mergeIds(itemIds, skuIds);
        List<Map<String, Object>> rows = visibleGifts(sourceList(
                "mall.gifts",
                orderClient.miniProgramMallGifts(null, 1, SOURCE_SIZE)
        )).stream()
                .filter(row -> matchesGift(row, orderAmountCent, quantity, productIds))
                .toList();
        return ApiResponse.ok(page(rows, resolvedPage, resolvedSize));
    }

    private List<Map<String, Object>> sourceList(String sourceName, ApiResponse<PageResult<Map<String, Object>>> response) {
        PageResult<Map<String, Object>> page = requireOk(response);
        if (page == null || page.list() == null) {
            log.warn("bff.mall.source.empty source={}", sourceName);
            return List.of();
        }
        return page.list().stream().map(this::copy).toList();
    }

    private <T> T requireOk(ApiResponse<T> response) {
        if (response == null || !response.success()) {
            throw new BizException("BFF_MALL_SOURCE_UNAVAILABLE", response == null ? "order runtime 服务无响应" : response.message());
        }
        return response.data();
    }

    private Map<String, List<Map<String, Object>>> mallHomeAdSlots() {
        try {
            ApiResponse<MiniProgramAdPageAdsResponse> response = menuClient.miniProgramAds(HOME_AD_PAGE_CODE);
            if (response == null || !response.success() || response.data() == null || response.data().slots() == null) {
                log.warn("bff.mall.home.ads.unavailable message={}", response == null ? "menu runtime 服务无响应" : response.message());
                return Map.of();
            }
            Map<String, List<Map<String, Object>>> slots = new LinkedHashMap<>();
            for (MiniProgramPageSlotAdsView slot : response.data().slots()) {
                if (slot == null || !hasText(slot.slotCode())) {
                    continue;
                }
                String slotCode = slot.slotCode();
                if (!HOME_TOP_BANNER_SLOT_CODE.equals(slotCode) && !HOME_SECONDARY_BANNER_SLOT_CODE.equals(slotCode)) {
                    continue;
                }
                List<Map<String, Object>> ads = (slot.ads() == null ? List.<MiniProgramAdView>of() : slot.ads())
                        .stream()
                        .filter(this::visibleAd)
                        .sorted(Comparator.comparingInt(MiniProgramAdView::sortOrder))
                        .map(this::mallHomeBanner)
                        .filter(row -> hasText(text(row.get("imageUrl"))))
                        .toList();
                slots.put(slotCode, ads);
            }
            return slots;
        } catch (RuntimeException ex) {
            log.warn("bff.mall.home.ads.failed", ex);
            return Map.of();
        }
    }

    private boolean visibleAd(MiniProgramAdView ad) {
        return ad != null && status(ad.status(), "enabled");
    }

    private Map<String, Object> mallHomeBanner(MiniProgramAdView ad) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", firstText(ad.adNo(), ad.adCode(), ad.id()));
        row.put("bannerId", firstText(ad.adNo(), ad.adCode(), ad.id()));
        row.put("title", text(ad.title()));
        row.put("subtitle", text(ad.subtitle()));
        row.put("imageUrl", firstText(ad.backgroundImage(), ad.imageUrl(), ad.materialImage(), ad.mobileImageUrl(), ad.iconImage()));
        row.put("path", firstText(ad.jumpPath(), ad.jumpTarget(), ad.jumpUrl()));
        row.put("targetPath", firstText(ad.jumpPath(), ad.jumpTarget(), ad.jumpUrl()));
        row.put("jumpType", text(ad.jumpType()));
        row.put("jumpTarget", text(ad.jumpTarget()));
        row.put("jumpPath", text(ad.jumpPath()));
        row.put("jumpUrl", text(ad.jumpUrl()));
        row.put("sortOrder", ad.sortOrder());
        return row;
    }

    private List<Map<String, Object>> visibleProducts(List<Map<String, Object>> rows) {
        return rows.stream().filter(this::visibleProduct).toList();
    }

    private boolean visibleProduct(Map<String, Object> row) {
        return status(row.get("publishStatus"), "published")
                && status(row.get("saleStatus"), "onSale")
                && hasMiniProgramChannel(row.get("channels"));
    }

    private List<Map<String, Object>> homeRecommendedProducts(List<Map<String, Object>> rows) {
        return rows.stream()
                .filter(this::homeRenderableProduct)
                .sorted(Comparator.<Map<String, Object>>comparingLong(this::salesCount).reversed()
                        .thenComparing((left, right) -> text(right.get("updatedAt")).compareTo(text(left.get("updatedAt"))))
                        .thenComparing(row -> productIdentity(row, "")))
                .limit(HOME_RECOMMENDED_PRODUCT_LIMIT)
                .toList();
    }

    private boolean homeRenderableProduct(Map<String, Object> row) {
        return hasText(productIdentity(row, ""))
                && hasText(text(row.get("title")))
                && hasProductImage(row);
    }

    private boolean hasProductImage(Map<String, Object> row) {
        if (hasText(text(row.get("mainImageUrl"))) || hasText(text(row.get("shareImageUrl")))) {
            return true;
        }
        Object galleryImages = row.get("galleryImages");
        if (galleryImages instanceof List<?> images) {
            for (Object image : images) {
                if (image instanceof Map<?, ?> map
                        && (hasText(text(map.get("url"))) || hasText(text(map.get("src"))))) {
                    return true;
                }
            }
        }
        return false;
    }

    private long salesCount(Map<String, Object> row) {
        Long value = number(row.get("salesCount"));
        return value == null ? 0 : Math.max(value, 0);
    }

    private List<Map<String, Object>> visibleCategories(List<Map<String, Object>> rows) {
        return rows.stream()
                .filter(row -> status(row.get("publishStatus"), "published"))
                .filter(row -> hasMiniProgramChannel(row.get("channels")))
                .toList();
    }

    private List<Map<String, Object>> visibleRecommendations(List<Map<String, Object>> rows, String placement) {
        return rows.stream()
                .filter(row -> status(row.get("publishStatus"), "published"))
                .filter(row -> hasMiniProgramChannel(row.get("channels")))
                .filter(row -> !hasText(placement) || normalize(placement).equals(normalize(text(row.get("placement")))))
                .toList();
    }

    private List<Map<String, Object>> visibleGifts(List<Map<String, Object>> rows) {
        OffsetDateTime now = OffsetDateTime.now();
        return rows.stream()
                .filter(row -> status(row.get("publishStatus"), "published"))
                .filter(row -> hasMiniProgramChannel(row.get("channels")))
                .filter(row -> withinWindow(row, now))
                .toList();
    }

    private boolean matchesGift(Map<String, Object> row, long amountCent, int quantity, Set<String> productIds) {
        String conditionType = normalize(text(row.get("conditionType")));
        if ("amount".equals(conditionType) || "fullamount".equals(conditionType)) {
            Long threshold = number(row.get("thresholdAmount"));
            if (threshold != null && amountCent < threshold) {
                return false;
            }
        }
        if ("quantity".equals(conditionType) || "fullquantity".equals(conditionType)) {
            Long threshold = number(row.get("thresholdQuantity"));
            if (threshold != null && quantity < threshold) {
                return false;
            }
        }
        return productIds.isEmpty() || listValue(row.get("applicableProductIds")).isEmpty()
                || listValue(row.get("applicableProductIds")).stream().anyMatch(productIds::contains);
    }

    private boolean withinWindow(Map<String, Object> row, OffsetDateTime now) {
        OffsetDateTime start = parseTime(row.get("startAt"));
        OffsetDateTime end = parseTime(row.get("endAt"));
        return (start == null || !now.isBefore(start)) && (end == null || !now.isAfter(end));
    }

    private OffsetDateTime parseTime(Object value) {
        String text = text(value);
        if (!hasText(text)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private Set<String> linkedProductIds(String recommendationId) {
        if (!hasText(recommendationId)) {
            return Set.of();
        }
        List<Map<String, Object>> recommendations = sourceList(
                "mall.recommendations",
                orderClient.miniProgramMallRecommendations(null, null, 1, SOURCE_SIZE)
        );
        for (Map<String, Object> row : visibleRecommendations(recommendations, null)) {
            if (equalsAny(recommendationId, row.get("poolId"), row.get("id"))) {
                return new LinkedHashSet<>(listValue(row.get("linkedProductIds")));
            }
        }
        return Set.of("__NO_MATCH__");
    }

    private boolean matchesProductIdentity(Map<String, Object> row, Set<String> ids) {
        return equalsAnySet(ids, row.get("spuId"), row.get("productCode"), row.get("id"));
    }

    private String productIdentity(Map<String, Object> row, String fallback) {
        return firstText(text(row.get("spuId")), text(row.get("productCode")), text(row.get("id")), fallback);
    }

    private List<Map<String, Object>> sortProducts(List<Map<String, Object>> rows, String sort) {
        if (!hasText(sort)) {
            return rows;
        }
        List<Map<String, Object>> sorted = new ArrayList<>(rows);
        String normalized = normalize(sort);
        Comparator<Map<String, Object>> comparator = switch (normalized) {
            case "priceasc", "minpriceasc" -> Comparator.comparing(row -> number(row.get("minPrice")), Comparator.nullsLast(Long::compareTo));
            case "pricedesc", "minpricedesc" -> Comparator.<Map<String, Object>, Long>comparing(row -> number(row.get("minPrice")), Comparator.nullsLast(Long::compareTo)).reversed();
            default -> Comparator.<Map<String, Object>, String>comparing(
                    row -> text(row.get("updatedAt")),
                    Comparator.nullsLast(String::compareTo)
            ).reversed();
        };
        sorted.sort(comparator);
        return sorted;
    }

    private PageResult<Map<String, Object>> page(List<Map<String, Object>> rows, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int from = Math.min((safePage - 1) * safeSize, rows.size());
        int to = Math.min(from + safeSize, rows.size());
        return new PageResult<>(rows.size(), rows.subList(from, to), safePage, safeSize);
    }

    private int resolvePage(int page, Integer current) {
        return Math.max(1, current == null ? page : current);
    }

    private int resolveSize(int size, Integer pageSize) {
        return Math.max(1, Math.min(pageSize == null ? size : pageSize, 100));
    }

    private boolean matchesList(Object value, String expected) {
        return !hasText(expected) || listValue(value).stream().anyMatch(item -> normalize(item).equals(normalize(expected)));
    }

    private Set<String> mergeIds(List<String> itemIds, List<String> skuIds) {
        Set<String> ids = new LinkedHashSet<>();
        addIds(ids, itemIds);
        addIds(ids, skuIds);
        return ids;
    }

    private void addIds(Set<String> ids, List<String> values) {
        if (values == null) {
            return;
        }
        values.stream()
                .flatMap(value -> List.of(value.split(",")).stream())
                .map(String::trim)
                .filter(this::hasText)
                .forEach(ids::add);
    }

    private List<String> listValue(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(this::text).filter(this::hasText).toList();
        }
        String text = text(value);
        if (!hasText(text)) {
            return List.of();
        }
        return List.of(text.split(",")).stream().map(String::trim).filter(this::hasText).toList();
    }

    private boolean hasMiniProgramChannel(Object value) {
        return listValue(value).stream().map(this::normalize).anyMatch("miniprogram"::equals);
    }

    private boolean status(Object actual, String expected) {
        return normalize(text(actual)).equals(normalize(expected));
    }

    private boolean equalsAny(String expected, Object... values) {
        String normalized = normalize(expected);
        for (Object value : values) {
            if (normalized.equals(normalize(text(value)))) {
                return true;
            }
        }
        return false;
    }

    private boolean equalsAnySet(Set<String> expected, Object... values) {
        for (Object value : values) {
            if (expected.contains(text(value))) {
                return true;
            }
        }
        return false;
    }

    private Long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        String text = text(value);
        if (!hasText(text)) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Map<String, Object> copy(Map<String, Object> row) {
        return row == null ? new LinkedHashMap<>() : new LinkedHashMap<>(row);
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
