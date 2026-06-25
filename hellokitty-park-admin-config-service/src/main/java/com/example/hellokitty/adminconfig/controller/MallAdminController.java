package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.service.MallAdminService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 管理平台商城中心接口。
 */
@Tag(name = "后台商城中心")
@RestController
@RequestMapping("/api/admin-config/mall")
public class MallAdminController {

    private static final Logger log = LoggerFactory.getLogger(MallAdminController.class);

    private final MallAdminService mallAdminService;

    public MallAdminController(MallAdminService mallAdminService) {
        this.mallAdminService = mallAdminService;
    }

    @GetMapping("/products")
    @Operation(summary = "分页查询商城商品", description = "返回 SPU、SKU、规格、媒体、配送、售后和票务关联字段。")
    @RateLimited(resource = "admin-config-http-mall-product-list")
    public ApiResponse<PageResult<MallAdminRecords.ProductView>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String saleStatus,
            @RequestParam(required = false) String productType,
            @RequestParam(required = false) String businessScope,
            @RequestParam(required = false) String shelfStatus,
            @RequestParam(required = false) String healthFlag,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String merchantId,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String updatedStartAt,
            @RequestParam(required = false) String updatedEndAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城商品 keyword={} publishStatus={} saleStatus={} page={} size={}",
                keyword, publishStatus, saleStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.products(
                keyword,
                publishStatus,
                saleStatus,
                productType,
                businessScope,
                shelfStatus,
                healthFlag,
                categoryId,
                merchantId,
                channel,
                updatedStartAt,
                updatedEndAt,
                resolvedPage,
                resolvedSize
        ));
    }

    @GetMapping("/products/{id}")
    @Operation(summary = "查询商城商品详情", description = "id 支持 spuId、productCode 或数据库 id。")
    @RateLimited(resource = "admin-config-http-mall-product-detail")
    public ApiResponse<MallAdminRecords.ProductView> product(@PathVariable String id) {
        log.info("查询商城商品详情 id={}", id);
        return ApiResponse.ok(mallAdminService.product(id));
    }

    @PostMapping("/products")
    @Operation(summary = "新增商城商品", description = "保存 SPU、SKU、规格、媒体、配送、售后、票务联动和发布字段。")
    @RateLimited(resource = "admin-config-http-mall-product-create")
    public ApiResponse<MallAdminRecords.ProductView> createProduct(@Valid @RequestBody MallAdminRecords.ProductUpsertRequest request) {
        log.info("新增商城商品 productCode={} title={}", request.productCode(), request.title());
        return ApiResponse.ok(mallAdminService.createProduct(request));
    }

    @PutMapping("/products/{id}")
    @Operation(summary = "编辑商城商品", description = "id 支持 spuId 或 productCode；请求体 productCode 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-mall-product-update")
    public ApiResponse<MallAdminRecords.ProductView> updateProduct(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.ProductUpsertRequest request
    ) {
        log.info("编辑商城商品 pathId={} productCode={}", id, request.productCode());
        return ApiResponse.ok(mallAdminService.updateProduct(id, request));
    }

    @PutMapping("/products")
    @Operation(summary = "保存商城商品", description = "兼容 collection PUT；按请求体 spuId/productCode 执行同一套商品 upsert。")
    @RateLimited(resource = "admin-config-http-mall-product-update")
    public ApiResponse<MallAdminRecords.ProductView> upsertProduct(@Valid @RequestBody MallAdminRecords.ProductUpsertRequest request) {
        log.info("兼容保存商城商品 spuId={} productCode={}", request.spuId(), request.productCode());
        return ApiResponse.ok(mallAdminService.createProduct(request));
    }

    @PatchMapping("/products/{id}/status")
    @Operation(summary = "变更商城商品状态", description = "支持 publishStatus 和 saleStatus 局部变更。")
    @RateLimited(resource = "admin-config-http-mall-product-status")
    public ApiResponse<MallAdminRecords.ProductView> updateProductStatus(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.ProductStatusUpdateRequest request
    ) {
        log.info("变更商城商品状态 id={} publishStatus={} saleStatus={} reasonText={}",
                id, request.publishStatus(), request.saleStatus(), request.reasonText());
        return ApiResponse.ok(mallAdminService.updateProductStatus(id, request));
    }

    @PatchMapping("/products/{id}/operation")
    @Operation(summary = "执行商城商品运营动作", description = "支持 submitReview、publish、offline、archive、deleteDraft。")
    @RateLimited(resource = "admin-config-http-mall-product-operation")
    public ApiResponse<MallAdminRecords.ProductView> operateProduct(
            @PathVariable String id,
            @RequestBody(required = false) MallAdminRecords.OperationRequest request
    ) {
        log.info("执行商城商品运营动作 id={} operation={}", id, request == null ? null : request.operationType());
        return ApiResponse.ok(mallAdminService.operateProduct(id, request));
    }

    @PostMapping("/products/{id}/operation")
    @Operation(summary = "执行商城商品运营动作", description = "兼容旧文档中的 POST operation 路径；业务语义与 PATCH 完全一致。")
    @RateLimited(resource = "admin-config-http-mall-product-operation")
    public ApiResponse<MallAdminRecords.ProductView> operateProductByPost(
            @PathVariable String id,
            @RequestBody(required = false) MallAdminRecords.OperationRequest request
    ) {
        log.info("兼容 POST 执行商城商品运营动作 id={} operation={}", id, request == null ? null : request.operationType());
        return ApiResponse.ok(mallAdminService.operateProduct(id, request));
    }

    @PostMapping("/products/{id}/publish-check")
    @Operation(summary = "商城商品发布检查", description = "检查图片、分类、SKU、库存、配送和票务关联是否满足发布条件。")
    @RateLimited(resource = "admin-config-http-mall-product-publish-check")
    public ApiResponse<MallAdminRecords.PublishCheckResult> checkProductPublish(@PathVariable String id) {
        log.info("商城商品发布检查 id={}", id);
        return ApiResponse.ok(mallAdminService.checkProductPublish(id));
    }

    @GetMapping("/categories")
    @Operation(summary = "分页查询商城分类", description = "返回分类层级、图标、Banner、发布状态和关联商品数量。")
    @RateLimited(resource = "admin-config-http-mall-category-list")
    public ApiResponse<PageResult<MallAdminRecords.CategoryView>> categories(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城分类 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.categories(keyword, publishStatus, resolvedPage, resolvedSize));
    }

    @GetMapping("/categories/tree")
    @Operation(summary = "查询商城分类树", description = "返回分类层级数据，兼容前端分类树接口。")
    @RateLimited(resource = "admin-config-http-mall-category-tree")
    public ApiResponse<PageResult<MallAdminRecords.CategoryView>> categoryTree(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "200") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城分类树 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.categoryTree(keyword, publishStatus, resolvedPage, resolvedSize));
    }

    @PostMapping("/categories")
    @Operation(summary = "新增商城分类", description = "保存分类层级、图标、Banner 和发布生命周期字段。")
    @RateLimited(resource = "admin-config-http-mall-category-create")
    public ApiResponse<MallAdminRecords.CategoryView> createCategory(@Valid @RequestBody MallAdminRecords.CategoryUpsertRequest request) {
        log.info("新增商城分类 categoryId={} title={}", request.categoryId(), request.title());
        return ApiResponse.ok(mallAdminService.upsertCategory(request));
    }

    @PutMapping("/categories/{id}")
    @Operation(summary = "编辑商城分类", description = "id 支持 categoryId；请求体 categoryId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-mall-category-update")
    public ApiResponse<MallAdminRecords.CategoryView> updateCategory(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.CategoryUpsertRequest request
    ) {
        log.info("编辑商城分类 pathId={} categoryId={}", id, request.categoryId());
        return ApiResponse.ok(mallAdminService.upsertCategory(request));
    }

    @PutMapping("/categories")
    @Operation(summary = "保存商城分类", description = "兼容 collection PUT；按请求体 categoryId 执行同一套分类 upsert。")
    @RateLimited(resource = "admin-config-http-mall-category-update")
    public ApiResponse<MallAdminRecords.CategoryView> upsertCategory(@Valid @RequestBody MallAdminRecords.CategoryUpsertRequest request) {
        log.info("兼容保存商城分类 categoryId={}", request.categoryId());
        return ApiResponse.ok(mallAdminService.upsertCategory(request));
    }

    @PatchMapping("/categories/{id}/operation")
    @Operation(summary = "执行商城分类运营动作", description = "支持 enable、disable、archive、deleteDraft。")
    @RateLimited(resource = "admin-config-http-mall-category-operation")
    public ApiResponse<MallAdminRecords.CategoryView> operateCategory(
            @PathVariable String id,
            @RequestBody(required = false) MallAdminRecords.OperationRequest request
    ) {
        log.info("执行商城分类运营动作 id={} operation={}", id, request == null ? null : request.operationType());
        return ApiResponse.ok(mallAdminService.operateCategory(id, request));
    }

    @GetMapping("/recommendations")
    @Operation(summary = "分页查询商城推荐池", description = "返回首页推荐、搜索热词、分类货架和购物车推荐配置。")
    @RateLimited(resource = "admin-config-http-mall-recommendation-list")
    public ApiResponse<PageResult<MallAdminRecords.RecommendationView>> recommendations(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String placement,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城推荐 keyword={} publishStatus={} placement={} page={} size={}", keyword, publishStatus, placement, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.recommendations(keyword, publishStatus, placement, resolvedPage, resolvedSize));
    }

    @PostMapping("/recommendations")
    @Operation(summary = "新增商城推荐池", description = "保存推荐位、热词、商品集合、排序和有效期。")
    @RateLimited(resource = "admin-config-http-mall-recommendation-create")
    public ApiResponse<MallAdminRecords.RecommendationView> createRecommendation(
            @Valid @RequestBody MallAdminRecords.RecommendationUpsertRequest request
    ) {
        log.info("新增商城推荐 poolId={} title={}", request.poolId(), request.title());
        return ApiResponse.ok(mallAdminService.upsertRecommendation(request));
    }

    @PutMapping("/recommendations/{id}")
    @Operation(summary = "编辑商城推荐池", description = "id 支持 poolId；请求体 poolId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-mall-recommendation-update")
    public ApiResponse<MallAdminRecords.RecommendationView> updateRecommendation(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.RecommendationUpsertRequest request
    ) {
        log.info("编辑商城推荐 pathId={} poolId={}", id, request.poolId());
        return ApiResponse.ok(mallAdminService.upsertRecommendation(request));
    }

    @PutMapping("/recommendations")
    @Operation(summary = "保存商城推荐池", description = "兼容 collection PUT；按请求体 poolId 执行同一套推荐池 upsert。")
    @RateLimited(resource = "admin-config-http-mall-recommendation-update")
    public ApiResponse<MallAdminRecords.RecommendationView> upsertRecommendation(
            @Valid @RequestBody MallAdminRecords.RecommendationUpsertRequest request
    ) {
        log.info("兼容保存商城推荐 poolId={}", request.poolId());
        return ApiResponse.ok(mallAdminService.upsertRecommendation(request));
    }

    @GetMapping("/gifts")
    @Operation(summary = "分页查询商城赠品规则", description = "返回满额赠、满件赠、指定商品赠和库存限制。")
    @RateLimited(resource = "admin-config-http-mall-gift-list")
    public ApiResponse<PageResult<MallAdminRecords.GiftRuleView>> giftRules(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String conditionType,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城赠品 keyword={} publishStatus={} conditionType={} page={} size={}", keyword, publishStatus, conditionType, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.giftRules(keyword, publishStatus, conditionType, startAt, endAt, resolvedPage, resolvedSize));
    }

    @PostMapping("/gifts")
    @Operation(summary = "新增商城赠品规则", description = "保存赠品条件、适用商品、赠品商品、数量和有效期。")
    @RateLimited(resource = "admin-config-http-mall-gift-create")
    public ApiResponse<MallAdminRecords.GiftRuleView> createGiftRule(@Valid @RequestBody MallAdminRecords.GiftRuleUpsertRequest request) {
        log.info("新增商城赠品 giftRuleId={} title={}", request.giftRuleId(), request.title());
        return ApiResponse.ok(mallAdminService.upsertGiftRule(request));
    }

    @PutMapping("/gifts/{id}")
    @Operation(summary = "编辑商城赠品规则", description = "id 支持 giftRuleId；请求体 giftRuleId 作为最终保存编码。")
    @RateLimited(resource = "admin-config-http-mall-gift-update")
    public ApiResponse<MallAdminRecords.GiftRuleView> updateGiftRule(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.GiftRuleUpsertRequest request
    ) {
        log.info("编辑商城赠品 pathId={} giftRuleId={}", id, request.giftRuleId());
        return ApiResponse.ok(mallAdminService.upsertGiftRule(request));
    }

    @PutMapping("/gifts")
    @Operation(summary = "保存商城赠品规则", description = "兼容 collection PUT；按请求体 giftRuleId 执行同一套赠品规则 upsert。")
    @RateLimited(resource = "admin-config-http-mall-gift-update")
    public ApiResponse<MallAdminRecords.GiftRuleView> upsertGiftRule(@Valid @RequestBody MallAdminRecords.GiftRuleUpsertRequest request) {
        log.info("兼容保存商城赠品 giftRuleId={}", request.giftRuleId());
        return ApiResponse.ok(mallAdminService.upsertGiftRule(request));
    }

    @PatchMapping("/gifts/{id}/status")
    @Operation(summary = "更新商城赠品规则状态", description = "按 giftRuleId 更新赠品规则发布状态，兼容前端独立启停接口。")
    @RateLimited(resource = "admin-config-http-mall-gift-status")
    public ApiResponse<MallAdminRecords.GiftRuleView> updateGiftRuleStatus(
            @PathVariable String id,
            @RequestBody MallAdminRecords.ProductStatusUpdateRequest request
    ) {
        log.info("更新商城赠品状态 pathId={} publishStatus={}", id, request.publishStatus());
        return ApiResponse.ok(mallAdminService.updateGiftRuleStatus(id, request));
    }

    @GetMapping("/inventory")
    @Operation(summary = "分页查询商城库存和配送", description = "按 SKU 查询价格、库存、仓点、渠道和配送限制。")
    @RateLimited(resource = "admin-config-http-mall-inventory-list")
    public ApiResponse<PageResult<MallAdminRecords.InventoryRecordView>> inventory(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        log.info("查询商城库存 keyword={} publishStatus={} page={} size={}", keyword, publishStatus, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.inventory(keyword, publishStatus, resolvedPage, resolvedSize));
    }

    @PutMapping("/inventory/{id}")
    @Operation(summary = "编辑商城 SKU 库存", description = "id 使用库存列表返回的 inventoryId。")
    @RateLimited(resource = "admin-config-http-mall-inventory-update")
    public ApiResponse<MallAdminRecords.InventoryRecordView> updateInventory(
            @PathVariable String id,
            @Valid @RequestBody MallAdminRecords.InventoryUpdateRequest request
    ) {
        log.info("编辑商城库存 id={} saleStatus={}", id, request.saleStatus());
        return ApiResponse.ok(mallAdminService.updateInventory(id, request));
    }

    @GetMapping("/delivery/options")
    @Operation(summary = "查询商城配送选项", description = "返回商城可绑定的第三方配送模板；当前商城中心不开放自提配置。")
    @RateLimited(resource = "admin-config-http-mall-delivery-options")
    public ApiResponse<MallAdminRecords.DeliveryOptions> deliveryOptions() {
        log.info("查询商城配送选项");
        return ApiResponse.ok(mallAdminService.deliveryOptions());
    }

    @GetMapping("/rule-conflicts")
    @Operation(summary = "查询商城规则冲突", description = "返回推荐位和赠品规则中已识别的时间、位置或适用范围冲突。")
    @RateLimited(resource = "admin-config-http-mall-rule-conflict-list")
    public ApiResponse<PageResult<MallAdminRecords.RuleConflictRecord>> ruleConflicts(
            HttpServletRequest request,
            @RequestParam(required = false) String scene,
            @RequestParam(required = false) String excludeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String placement,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) String conditionType,
            @RequestParam(required = false) String publishStatus,
            @RequestParam(required = false) String startAt,
            @RequestParam(required = false) String endAt,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(required = false) Integer current,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer pageSize
    ) {
        int resolvedPage = current == null ? page : current;
        int resolvedSize = pageSize == null ? size : pageSize;
        MallAdminRecords.RuleConflictQuery query = new MallAdminRecords.RuleConflictQuery(
                scene,
                excludeId,
                keyword,
                placement,
                sourceType,
                readListQuery(request, "linkedProductIds"),
                conditionType,
                readListQuery(request, "applicableProductIds"),
                readListQuery(request, "giftProductIds"),
                publishStatus,
                startAt,
                endAt
        );
        log.info("查询商城规则冲突 scene={} excludeId={} placement={} sourceType={} conditionType={} page={} size={}",
                scene, excludeId, placement, sourceType, conditionType, resolvedPage, resolvedSize);
        return ApiResponse.ok(mallAdminService.ruleConflicts(query, resolvedPage, resolvedSize));
    }

    @GetMapping("/ticket-options")
    @Operation(summary = "查询可关联票务商品", description = "给商城商品套票、加购票、赠票选择器使用。")
    @RateLimited(resource = "admin-config-http-mall-ticket-options")
    public ApiResponse<List<MallAdminRecords.TicketProductOption>> ticketOptions(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "50") int limit
    ) {
        log.info("查询商城可关联票务商品 keyword={} limit={}", keyword, limit);
        return ApiResponse.ok(mallAdminService.ticketProductOptions(keyword, limit));
    }

    private List<String> readListQuery(HttpServletRequest request, String name) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        appendParameterValues(values, request.getParameterValues(name));
        appendParameterValues(values, request.getParameterValues(name + "[]"));
        return new ArrayList<>(values);
    }

    private void appendParameterValues(LinkedHashSet<String> target, String[] values) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            target.add(value.trim());
        }
    }
}
