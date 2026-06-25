package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.service.MallAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;

/**
 * BFF 调用的 admin-config 商城只读接口。
 */
@Tag(name = "后台商城内部只读接口")
@RestController
@RequestMapping("/api/admin-config/mini-program/mall")
public class InternalMiniProgramMallController {

    private static final Logger log = LoggerFactory.getLogger(InternalMiniProgramMallController.class);

    private static final String PUBLISHED = "published";

    private static final String ON_SALE = "onSale";

    private static final String MINI_PROGRAM_CHANNEL = "miniProgram";

    private static final int SOURCE_SIZE = 500;

    private final MallAdminService mallAdminService;

    public InternalMiniProgramMallController(MallAdminService mallAdminService) {
        this.mallAdminService = mallAdminService;
    }

    @GetMapping("/products")
    @Operation(summary = "查询小程序可见商城商品", description = "BFF 使用，只返回已发布、在售且包含 miniProgram 渠道的商城商品。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-product-list")
    public ApiResponse<PageResult<MallAdminRecords.ProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String merchantId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("内部查询小程序商城商品 keyword={} categoryId={} merchantId={} page={} size={}",
                keyword, categoryId, merchantId, resolvedPage, resolvedSize);
        List<MallAdminRecords.ProductView> visible = rows(mallAdminService.products(
                keyword,
                PUBLISHED,
                ON_SALE,
                null,
                null,
                null,
                null,
                categoryId,
                merchantId,
                "miniProgram",
                null,
                null,
                1,
                SOURCE_SIZE
        )).stream()
                .filter(this::visibleProduct)
                .toList();
        return ApiResponse.ok(page(visible, resolvedPage, resolvedSize));
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "查询小程序可见商城商品详情", description = "BFF 使用，只允许读取已发布、在售且包含 miniProgram 渠道的商品。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-product-detail")
    public ApiResponse<MallAdminRecords.ProductView> product(@PathVariable String id) {
        log.info("内部查询小程序商城商品详情 id={}", id);
        MallAdminRecords.ProductView product = mallAdminService.product(id);
        if (!visibleProduct(product)) {
            throw new BizException("BFF_MALL_PRODUCT_NOT_AVAILABLE", "商城商品未发布、未在售或未开放小程序渠道");
        }
        return ApiResponse.ok(product);
    }

    @GetMapping("/categories")
    @Operation(summary = "查询小程序可见商城分类", description = "BFF 使用，只返回已发布且包含 miniProgram 渠道的分类。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-category-list")
    public ApiResponse<PageResult<MallAdminRecords.CategoryView>> categories(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("内部查询小程序商城分类 keyword={} page={} size={}", keyword, resolvedPage, resolvedSize);
        List<MallAdminRecords.CategoryView> visible = rows(mallAdminService.categoryTree(keyword, PUBLISHED, 1, SOURCE_SIZE)).stream()
                .filter(this::visibleCategory)
                .toList();
        return ApiResponse.ok(page(visible, resolvedPage, resolvedSize));
    }

    @GetMapping("/categories/tree")
    @Operation(summary = "查询小程序可见商城分类树", description = "BFF 使用，只返回已发布且包含 miniProgram 渠道的分类树节点。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-category-tree")
    public ApiResponse<PageResult<MallAdminRecords.CategoryView>> categoryTree(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "200") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        return categories(keyword, page, current, size, pageSize);
    }

    @GetMapping("/recommendations")
    @Operation(summary = "查询小程序可见商城推荐位", description = "BFF 使用，只返回已发布且包含 miniProgram 渠道的推荐位。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-recommendation-list")
    public ApiResponse<PageResult<MallAdminRecords.RecommendationView>> recommendations(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String placement,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("内部查询小程序商城推荐 keyword={} placement={} page={} size={}", keyword, placement, resolvedPage, resolvedSize);
        List<MallAdminRecords.RecommendationView> visible = rows(mallAdminService.recommendations(keyword, PUBLISHED, placement, 1, SOURCE_SIZE)).stream()
                .filter(this::visibleRecommendation)
                .filter(view -> !hasText(placement) || normalize(placement).equals(normalize(view.placement())))
                .toList();
        return ApiResponse.ok(page(visible, resolvedPage, resolvedSize));
    }

    @GetMapping("/gifts")
    @Operation(summary = "查询小程序可见商城赠品规则", description = "BFF 使用，只返回已发布、当前生效且包含 miniProgram 渠道的赠品规则。")
    @RateLimited(resource = "admin-config-http-mini-program-mall-gift-list")
    public ApiResponse<PageResult<MallAdminRecords.GiftRuleView>> gifts(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("内部查询小程序商城赠品 keyword={} page={} size={}", keyword, resolvedPage, resolvedSize);
        OffsetDateTime now = OffsetDateTime.now();
        List<MallAdminRecords.GiftRuleView> visible = rows(mallAdminService.giftRules(keyword, PUBLISHED, null, null, null, 1, SOURCE_SIZE)).stream()
                .filter(this::visibleGift)
                .filter(view -> withinWindow(view.startAt(), view.endAt(), now))
                .toList();
        return ApiResponse.ok(page(visible, resolvedPage, resolvedSize));
    }

    private boolean visibleProduct(MallAdminRecords.ProductView view) {
        return view != null
                && status(view.publishStatus(), PUBLISHED)
                && status(view.saleStatus(), ON_SALE)
                && visibleInMiniProgram(view.channels());
    }

    private boolean visibleCategory(MallAdminRecords.CategoryView view) {
        return view != null
                && status(view.publishStatus(), PUBLISHED)
                && visibleInMiniProgram(view.channels());
    }

    private boolean visibleRecommendation(MallAdminRecords.RecommendationView view) {
        return view != null
                && status(view.publishStatus(), PUBLISHED)
                && visibleInMiniProgram(view.channels());
    }

    private boolean visibleGift(MallAdminRecords.GiftRuleView view) {
        return view != null
                && status(view.publishStatus(), PUBLISHED)
                && visibleInMiniProgram(view.channels());
    }

    private boolean withinWindow(String startAt, String endAt, OffsetDateTime now) {
        OffsetDateTime start = parseTime(startAt);
        OffsetDateTime end = parseTime(endAt);
        return (start == null || !now.isBefore(start)) && (end == null || !now.isAfter(end));
    }

    private OffsetDateTime parseTime(String value) {
        if (!hasText(value)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private boolean visibleInMiniProgram(List<String> channels) {
        return channels != null && channels.stream().anyMatch(channel -> normalize(channel).equals(normalize(MINI_PROGRAM_CHANNEL)));
    }

    private boolean status(String actual, String expected) {
        return normalize(actual).equals(normalize(expected));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private <T> List<T> rows(PageResult<T> pageResult) {
        return pageResult == null || pageResult.list() == null ? List.of() : pageResult.list();
    }

    private <T> PageResult<T> page(List<T> rows, int page, int size) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int from = Math.min((safePage - 1) * safeSize, rows.size());
        int to = Math.min(from + safeSize, rows.size());
        return new PageResult<>(rows.size(), rows.subList(from, to), safePage, safeSize);
    }
}
