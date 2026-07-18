package com.example.hellokitty.adminconfig.repository;

import com.example.hellokitty.adminconfig.dto.mall.MallAdminRecords;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.CategoryRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.GiftRuleRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.InventoryRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.ProductRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.RecommendationRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.SkuRow;
import com.example.hellokitty.adminconfig.mapper.MallAdminMapper.TicketProductOptionRow;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 管理后台商城配置仓库。
 */
@Repository
public class MallAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MallAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> PRODUCT_TYPES = Set.of("normal", "exchange", "gift", "virtual");

    private static final Set<String> BUSINESS_SCOPES = Set.of("mall", "ticket", "hotel", "member", "marketing", "dining");

    private static final Set<String> SALE_STATUSES = Set.of("onSale", "offSale", "soldOut", "preSale");

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

    private static final Set<String> SHELF_STATUSES = Set.of("configured", "partial", "missing");

    private static final Set<String> HEALTH_FLAGS = Set.of(
            "missingImage", "missingSku", "missingStock", "missingShelf", "missingDelivery", "missingDeliveryConfig", "ready"
    );

    private static final Set<String> FULFILLMENT_METHODS = Set.of("express", "selfPickup", "parkPickup", "hotelDelivery", "none");

    private static final Set<String> PRODUCT_OPERATIONS = Set.of("submitReview", "publish", "offline", "archive", "deleteDraft");

    private static final Set<String> CATEGORY_OPERATIONS = Set.of("enable", "disable", "archive", "deleteDraft");

    private static final Set<String> SHIPPING_MODES = Set.of("express", "pickup", "none");

    private static final Set<String> WAREHOUSE_TYPES = Set.of("centralWarehouse", "parkStore", "hotelConcierge", "pickupPoint");

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<MallAdminRecords.ImageAsset>> IMAGE_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<MallAdminRecords.SkuSpecGroup>> SPEC_GROUP_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<MallAdminRecords.Sku>> SKU_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<MallAdminRecords.ShippingRule> SHIPPING_RULE_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<MallAdminRecords.AuditRecord>> AUDIT_LIST_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<List<MallAdminRecords.TicketBundleRule>> TICKET_BUNDLE_RULE_LIST_TYPE = new TypeReference<>() {
    };

    private final MallAdminMapper mallAdminMapper;

    private final ObjectMapper objectMapper;

    public MallAdminRepository(MallAdminMapper mallAdminMapper, ObjectMapper objectMapper) {
        this.mallAdminMapper = mallAdminMapper;
        this.objectMapper = objectMapper;
    }

    public PageResult<MallAdminRecords.ProductView> findProducts(
            String keyword,
            String publishStatus,
            String saleStatus,
            String productType,
            String businessScope,
            String shelfStatus,
            String healthFlag,
            String categoryId,
            String merchantId,
            String channel,
            String updatedStartAt,
            String updatedEndAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        String normalizedSaleStatus = normalizeOptionalSaleStatus(saleStatus);
        String normalizedProductType = normalizeOptionalProductType(productType);
        String normalizedBusinessScope = normalizeOptionalBusinessScope(businessScope);
        String normalizedShelfStatus = normalizeOptionalShelfStatus(shelfStatus);
        String normalizedHealthFlag = normalizeOptionalHealthFlag(healthFlag);
        OffsetDateTime updatedStart = parseApiTime(updatedStartAt);
        OffsetDateTime updatedEndExclusive = parseApiTime(updatedEndAt);
        if (updatedEndExclusive != null) {
            updatedEndExclusive = updatedEndExclusive.plusMinutes(1);
        }
        long total = mallAdminMapper.countProducts(
                trimToNull(keyword),
                normalizedPublishStatus,
                normalizedSaleStatus,
                normalizedProductType,
                normalizedBusinessScope,
                normalizedShelfStatus,
                normalizedHealthFlag,
                trimToNull(categoryId),
                trimToNull(merchantId),
                trimToNull(channel),
                updatedStart,
                updatedEndExclusive
        );
        List<MallAdminRecords.ProductView> list = mallAdminMapper.findProductRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        normalizedSaleStatus,
                        normalizedProductType,
                        normalizedBusinessScope,
                        normalizedShelfStatus,
                        normalizedHealthFlag,
                        trimToNull(categoryId),
                        trimToNull(merchantId),
                        trimToNull(channel),
                        updatedStart,
                        updatedEndExclusive,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toProductView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MallAdminRecords.ProductView findProduct(String identity) {
        return toProductView(resolveProduct(identity));
    }

    public MallAdminRecords.ProductView upsertProduct(MallAdminRecords.ProductUpsertRequest request) {
        String productCode = firstText(request.productCode(), request.spuId(), nextBusinessCode("MALL_PRODUCT"));
        String spuId = firstText(request.spuId(), productCode);
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        ProductRow existing = mallAdminMapper.findProductRowByIdentity(spuId);
        if (existing == null && !spuId.equals(productCode)) {
            existing = mallAdminMapper.findProductRowByIdentity(productCode);
        }
        List<MallAdminRecords.Sku> skus = normalizeSkus(spuId, request.skus());
        List<String> ticketProductCodes = normalizeTicketProductCodes(request.ticketProductCodes(), request.ticketBundleRules());
        validateTicketProducts(ticketProductCodes);
        String productType = normalizeProductType(request.productType());
        String businessScope = normalizeBusinessScope(defaultText(request.businessScope(), inferBusinessScope(productType)));
        String publishStatus = normalizePublishStatus(request.publishStatus());
        String saleStatus = normalizeSaleStatus(defaultText(request.saleStatus(), "offSale"));
        MallAdminRecords.ShippingRule shippingRule = normalizeShippingRule(request.shippingRule(), productType);
        List<String> fulfillmentMethods = normalizeFulfillmentMethods(request.fulfillmentMethods(), shippingRule);
        String shelfStatus = normalizeShelfStatus(request.shelfStatus(), publishStatus, saleStatus);
        List<String> healthFlags = normalizeHealthFlags(request.healthFlags(), request.mainImageUrl(), request.galleryImages(), skus, shelfStatus, shippingRule, productType);
        List<MallAdminRecords.AuditRecord> audits = existing == null
                ? new ArrayList<>()
                : new ArrayList<>(readList(existing.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(new MallAdminRecords.AuditRecord(
                "MALL_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                existing == null ? "新增商品" : "编辑商品",
                operator,
                formatTime(now),
                "管理后台保存商城商品配置"
        ));
        int affected = mallAdminMapper.upsertProduct(
                spuId,
                productCode,
                requireText(request.title(), "title"),
                trimToNull(request.subtitle()),
                writeJson(defaultList(request.categoryIds(), List.of()), List.of()),
                trimToNull(request.brandName()),
                trimToNull(request.characterName()),
                requireText(request.merchantId(), "merchantId"),
                requireText(request.merchantName(), "merchantName"),
                productType,
                businessScope,
                trimToNull(request.linkedBizId()),
                trimToNull(request.linkedBizTitle()),
                trimToNull(request.linkedBizRuleText()),
                writeJson(defaultList(request.memberLevelCodes(), List.of()), List.of()),
                request.pointsPrice(),
                shelfStatus,
                writeJson(healthFlags, List.of()),
                writeJson(fulfillmentMethods, List.of()),
                writeJson(defaultList(request.tags(), List.of()), List.of()),
                trimToNull(request.salesText()),
                value(request.minPrice()),
                Math.max(value(request.maxPrice()), value(request.minPrice())),
                request.marketMinPrice(),
                request.marketMaxPrice(),
                saleStatus,
                parseApiTime(request.saleStartAt()),
                parseApiTime(request.saleEndAt()),
                defaultText(request.mainImageUrl(), ""),
                writeJson(defaultList(request.galleryImages(), List.of()), List.of()),
                writeJson(defaultList(request.detailImages(), List.of()), List.of()),
                defaultText(request.detailHtml(), ""),
                trimToNull(request.shareTitle()),
                trimToNull(request.shareImageUrl()),
                trimToNull(request.servicePhone()),
                writeJson(defaultMap(request.paramGroups()), Map.of()),
                Math.max(value(request.limitPerOrder()), 1),
                request.limitPerMember(),
                request.canRefund() == null || request.canRefund(),
                request.canAfterSale() == null || request.canAfterSale(),
                defaultText(request.afterSaleRule(), "按商城售后规则处理。"),
                writeJson(defaultList(request.couponIds(), List.of()), List.of()),
                trimToNull(request.promotionText()),
                writeJson(defaultList(request.recommendProductIds(), List.of()), List.of()),
                writeJson(defaultList(request.specGroups(), List.of()), List.of()),
                writeJson(skus, List.of()),
                writeJson(shippingRule, null),
                writeJson(audits, List.of()),
                writeJson(ticketProductCodes, List.of()),
                writeJson(defaultList(request.ticketBundleRules(), List.of()), List.of()),
                publishStatus,
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                operator,
                now
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存商城商品失败");
        }
        persistSkus(spuId, operator, now, skus);
        return findProduct(spuId);
    }

    public MallAdminRecords.ProductView updateProductStatus(String identity, MallAdminRecords.ProductStatusUpdateRequest request) {
        ProductRow row = resolveProduct(identity);
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        String publishStatus = StringUtils.hasText(request.publishStatus())
                ? normalizePublishStatus(request.publishStatus())
                : row.publishStatus();
        String saleStatus = StringUtils.hasText(request.saleStatus())
                ? normalizeSaleStatus(request.saleStatus())
                : row.saleStatus();
        if (requiresPublishCheck(row, publishStatus, saleStatus)) {
            ensureProductPublishCheckPassed(row.spuId());
        }
        List<MallAdminRecords.AuditRecord> audits = new ArrayList<>(readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(buildProductStatusAuditRecord(row, publishStatus, saleStatus, operator, now, trimToNull(request.reasonText())));
        int affected = mallAdminMapper.updateProductStatus(
                row.spuId(),
                publishStatus,
                saleStatus,
                writeJson(audits, List.of()),
                operator,
                now
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MALL_PRODUCT_NOT_FOUND", "商城商品不存在");
        }
        return findProduct(row.spuId());
    }

    public MallAdminRecords.ProductView operateProduct(String identity, MallAdminRecords.OperationRequest request) {
        ProductRow row = resolveProduct(identity);
        String operation = normalizeOperation(request == null ? null : firstText(request.operationType(), request.operation(), request.action()), PRODUCT_OPERATIONS,
                "ADMIN_MALL_PRODUCT_OPERATION_INVALID", "商品操作类型不合法");
        validateProductOperation(row, operation);
        String operator = normalizeOperator(request == null ? null : request.operator());
        String reasonText = request == null ? null : firstText(request.reasonText(), request.reason(), request.remark());
        String publishStatus = row.publishStatus();
        String saleStatus = row.saleStatus();
        switch (operation) {
            case "submitReview" -> publishStatus = "pendingReview";
            case "publish" -> {
                ensureProductPublishCheckPassed(row.spuId());
                publishStatus = "published";
                saleStatus = "onSale";
            }
            case "offline" -> {
                publishStatus = "offline";
                saleStatus = "offSale";
            }
            case "archive", "deleteDraft" -> {
                publishStatus = "archived";
                saleStatus = "offSale";
            }
            default -> throw new BizException("ADMIN_MALL_PRODUCT_OPERATION_INVALID", "商品操作类型不合法");
        }
        OffsetDateTime now = OffsetDateTime.now();
        List<MallAdminRecords.AuditRecord> audits = new ArrayList<>(readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of()));
        audits.add(new MallAdminRecords.AuditRecord(
                "MALL_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                productOperationAction(operation),
                operator,
                formatTime(now),
                firstText(reasonText, productOperationAction(operation))
        ));
        int affected = "deleteDraft".equals(operation)
                ? mallAdminMapper.updateProductDeleted(row.spuId(), publishStatus, saleStatus, writeJson(audits, List.of()), operator, now)
                : mallAdminMapper.updateProductStatus(row.spuId(), publishStatus, saleStatus, writeJson(audits, List.of()), operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_MALL_PRODUCT_NOT_FOUND", "商城商品不存在");
        }
        if ("deleteDraft".equals(operation)) {
            return MallRuntimeSanitizer.sanitizeProductView(toProductView(row));
        }
        return findProduct(row.spuId());
    }

    private boolean requiresPublishCheck(ProductRow row, String publishStatus, String saleStatus) {
        boolean publishing = "published".equals(publishStatus) && !"published".equals(row.publishStatus());
        boolean goingOnSale = "onSale".equals(saleStatus) && !"onSale".equals(row.saleStatus());
        return publishing || goingOnSale;
    }

    private void ensureProductPublishCheckPassed(String productId) {
        MallAdminRecords.PublishCheckResult checkResult = checkProductPublish(productId);
        if (!checkResult.passed()) {
            String firstReason = checkResult.items().stream()
                    .filter(item -> !item.passed())
                    .map(MallAdminRecords.PublishCheckItem::reason)
                    .filter(StringUtils::hasText)
                    .findFirst()
                    .orElse("商品发布检查未通过");
            throw new BizException("ADMIN_MALL_PRODUCT_PUBLISH_CHECK_FAILED", firstReason);
        }
    }

    public MallAdminRecords.PublishCheckResult checkProductPublish(String identity) {
        MallAdminRecords.ProductView product = toProductView(resolveProduct(identity));
        List<MallAdminRecords.PublishCheckItem> items = new ArrayList<>();
        addPublishCheck(
                items,
                "baseInfo",
                "基础信息",
                StringUtils.hasText(product.title())
                        && StringUtils.hasText(product.productType())
                        && StringUtils.hasText(product.merchantId())
                        && StringUtils.hasText(product.merchantName()),
                "商品名称、商品类型和商户上下文不能为空",
                "basic",
                "blocker",
                "去基础信息补齐商品名称、类型和商户信息"
        );
        addPublishCheck(
                items,
                "category",
                "商城分类",
                hasPublishedCategory(product),
                "至少需要绑定一个已发布商城分类",
                "basic.categoryIds",
                "blocker",
                "去基础信息选择已启用分类"
        );
        addPublishCheck(
                items,
                "mainImage",
                "商品主图",
                StringUtils.hasText(product.mainImageUrl()),
                "主图不能为空",
                "media.mainImageUrl",
                "blocker",
                "去媒体详情补主图"
        );
        addPublishCheck(
                items,
                "detail",
                "商品详情",
                hasProductDetail(product),
                "详情图文不能为空",
                "media.detail",
                "blocker",
                "去媒体详情补详情图或详情文本"
        );
        addPublishCheck(
                items,
                "sku",
                "SKU 配置",
                hasValidSku(product),
                "至少需要配置一个 SKU",
                "sku",
                "blocker",
                "补齐规格和 SKU 后再发布"
        );
        addPublishCheck(
                items,
                "stock",
                "可售库存",
                hasAvailableStock(product),
                "SKU 可售库存不足",
                "sku.stock",
                "blocker",
                "补齐可售库存或调整 SKU 售卖状态"
        );
        addPublishCheck(
                items,
                "delivery",
                "配送配置",
                hasDeliveryConfig(product),
                "第三方配送模板配置不完整或当前商品不支持配送方式",
                "trade.shippingRule.deliveryTemplateId",
                "blocker",
                "绑定可用第三方配送模板或将虚拟商品设为无需物流"
        );
        addPublishCheck(
                items,
                "afterSale",
                "售后规则",
                hasAfterSaleRule(product),
                "售后规则不能为空",
                "trade.afterSaleRule",
                "blocker",
                "去交易配送补售后规则"
        );
        addPublishCheck(
                items,
                "channel",
                "小程序渠道",
                hasMiniProgramChannel(product),
                "商品未开放小程序渠道",
                "marketing.channels",
                "blocker",
                "去货架营销勾选小程序渠道"
        );
        addPublishCheck(
                items,
                "recommendGiftConflict",
                "推荐赠品冲突",
                true,
                "推荐位或赠品规则存在冲突",
                "marketing",
                "blocker",
                "去货架营销处理推荐位或赠品规则冲突"
        );
        boolean passed = items.stream().allMatch(MallAdminRecords.PublishCheckItem::passed);
        return new MallAdminRecords.PublishCheckResult(passed, items);
    }

    public PageResult<MallAdminRecords.CategoryView> findCategories(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = mallAdminMapper.countCategories(trimToNull(keyword), normalizedPublishStatus);
        List<MallAdminRecords.CategoryView> list = mallAdminMapper.findCategoryRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toCategoryView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MallAdminRecords.DeliveryOptions deliveryOptions() {
        return new MallAdminRecords.DeliveryOptions(
                List.of(
                        new MallAdminRecords.DeliveryOption(
                                "thirdPartyStandardExpress",
                                "第三方标准快递模板",
                                false,
                                "thirdPartyExpress",
                                "第三方配送",
                                "首重/续重按供应商模板计费",
                                "大陆地区可配送，港澳台及偏远地区按模板限制",
                                true
                        ),
                        new MallAdminRecords.DeliveryOption(
                                "thirdPartyFreeShipping",
                                "第三方包邮模板",
                                false,
                                "thirdPartyExpress",
                                "第三方配送",
                                "满足包邮门槛后免运费",
                                "大陆地区可配送，港澳台及偏远地区按模板限制",
                                true
                        )
                ),
                List.of()
        );
    }

    public PageResult<MallAdminRecords.RuleConflictRecord> ruleConflicts(MallAdminRecords.RuleConflictQuery query, int page, int size) {
        String scene = query == null ? null : trimToNull(query.scene());
        if (scene == null) {
            return legacyRuleConflicts(query == null ? null : query.keyword(), page, size);
        }
        return switch (scene) {
            case "recommendation" -> recommendationRuleConflicts(query, page, size);
            case "gift" -> giftRuleConflicts(query, page, size);
            default -> throw new BizException("ADMIN_MALL_RULE_CONFLICT_SCENE_INVALID", "scene 不合法");
        };
    }

    private PageResult<MallAdminRecords.RuleConflictRecord> legacyRuleConflicts(String keyword, int page, int size) {
        String normalizedKeyword = trimToNull(keyword);
        List<MallAdminRecords.RuleConflictRecord> conflicts = new ArrayList<>();
        List<RecommendationRow> recommendations = mallAdminMapper.findRecommendationRows(null, null, null, 500, 0);
        for (int i = 0; i < recommendations.size(); i++) {
            RecommendationRow left = recommendations.get(i);
            for (int j = i + 1; j < recommendations.size(); j++) {
                RecommendationRow right = recommendations.get(j);
                if (isActiveRule(left.publishStatus())
                        && isActiveRule(right.publishStatus())
                        && sameText(left.placement(), right.placement())
                        && timeOverlaps(left.startAt(), left.endAt(), right.startAt(), right.endAt())) {
                    MallAdminRecords.RuleConflictRecord conflict = new MallAdminRecords.RuleConflictRecord(
                            "REC_" + left.poolId() + "_" + right.poolId(),
                            left.title(),
                            "推荐位 " + left.placement() + " 与 " + right.title() + " 在有效期内重叠"
                    );
                    if (matchesConflictKeyword(conflict, normalizedKeyword)) {
                        conflicts.add(conflict);
                    }
                }
            }
        }
        List<GiftRuleRow> gifts = mallAdminMapper.findGiftRuleRows(null, null, null, null, null, 500, 0);
        for (int i = 0; i < gifts.size(); i++) {
            GiftRuleRow left = gifts.get(i);
            for (int j = i + 1; j < gifts.size(); j++) {
                GiftRuleRow right = gifts.get(j);
                if (isActiveRule(left.publishStatus())
                        && isActiveRule(right.publishStatus())
                        && sameText(left.conditionType(), right.conditionType())
                        && sameText(left.applicableProductIds(), right.applicableProductIds())
                        && timeOverlaps(left.startAt(), left.endAt(), right.startAt(), right.endAt())) {
                    MallAdminRecords.RuleConflictRecord conflict = new MallAdminRecords.RuleConflictRecord(
                            "GIFT_" + left.giftRuleId() + "_" + right.giftRuleId(),
                            left.title(),
                            "赠品规则适用商品和有效期与 " + right.title() + " 重叠"
                    );
                    if (matchesConflictKeyword(conflict, normalizedKeyword)) {
                        conflicts.add(conflict);
                    }
                }
            }
        }
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), conflicts.size());
        int to = Math.min(from + window.limit(), conflicts.size());
        return new PageResult<>(conflicts.size(), conflicts.subList(from, to));
    }

    private PageResult<MallAdminRecords.RuleConflictRecord> recommendationRuleConflicts(
            MallAdminRecords.RuleConflictQuery query,
            int page,
            int size
    ) {
        String publishStatus = normalizeOptionalPublishStatus(query.publishStatus());
        if (publishStatus != null && !isActiveRule(publishStatus)) {
            return new PageResult<>(0, List.of());
        }
        String placement = requireText(query.placement(), "placement");
        String sourceType = requireText(query.sourceType(), "sourceType");
        OffsetDateTime startAt = parseApiTime(query.startAt());
        OffsetDateTime endAt = parseApiTime(query.endAt());
        String excludeId = trimToNull(query.excludeId());
        String keyword = trimToNull(query.keyword());
        Set<String> linkedProductIds = normalizeConflictIds(query.linkedProductIds());
        List<MallAdminRecords.RuleConflictRecord> conflicts = new ArrayList<>();
        for (RecommendationRow row : mallAdminMapper.findRecommendationRows(null, null, null, 500, 0)) {
            if (!isActiveRule(row.publishStatus())
                    || !sameText(placement, row.placement())
                    || isSameBusinessIdentity(excludeId, row.poolId())
                    || !timeOverlaps(startAt, endAt, row.startAt(), row.endAt())
                    || !matchesRecommendationConflict(sourceType, keyword, linkedProductIds, row)) {
                continue;
            }
            conflicts.add(new MallAdminRecords.RuleConflictRecord(
                    "REC_" + firstText(excludeId, "CURRENT") + "_" + row.poolId(),
                    row.title(),
                    buildRecommendationConflictReason(sourceType, keyword, linkedProductIds, row)
            ));
        }
        return pageConflicts(conflicts, page, size);
    }

    private PageResult<MallAdminRecords.RuleConflictRecord> giftRuleConflicts(
            MallAdminRecords.RuleConflictQuery query,
            int page,
            int size
    ) {
        String publishStatus = normalizeOptionalPublishStatus(query.publishStatus());
        if (publishStatus != null && !isActiveRule(publishStatus)) {
            return new PageResult<>(0, List.of());
        }
        String conditionType = requireText(query.conditionType(), "conditionType");
        OffsetDateTime startAt = parseApiTime(query.startAt());
        OffsetDateTime endAt = parseApiTime(query.endAt());
        String excludeId = trimToNull(query.excludeId());
        Set<String> applicableProductIds = normalizeConflictIds(query.applicableProductIds());
        Set<String> giftProductIds = normalizeConflictIds(query.giftProductIds());
        List<MallAdminRecords.RuleConflictRecord> conflicts = new ArrayList<>();
        for (GiftRuleRow row : mallAdminMapper.findGiftRuleRows(null, null, null, null, null, 500, 0)) {
            Set<String> existingApplicableProductIds = normalizeConflictIds(readList(row.applicableProductIds(), STRING_LIST_TYPE, List.of()));
            if (!isActiveRule(row.publishStatus())
                    || !sameText(conditionType, row.conditionType())
                    || isSameBusinessIdentity(excludeId, row.giftRuleId())
                    || !timeOverlaps(startAt, endAt, row.startAt(), row.endAt())
                    || !hasIntersection(applicableProductIds, existingApplicableProductIds)) {
                continue;
            }
            Set<String> existingGiftProductIds = normalizeConflictIds(readList(row.giftProductIds(), STRING_LIST_TYPE, List.of()));
            conflicts.add(new MallAdminRecords.RuleConflictRecord(
                    "GIFT_" + firstText(excludeId, "CURRENT") + "_" + row.giftRuleId(),
                    row.title(),
                    buildGiftConflictReason(giftProductIds, existingGiftProductIds, row)
            ));
        }
        return pageConflicts(conflicts, page, size);
    }

    public MallAdminRecords.CategoryView upsertCategory(MallAdminRecords.CategoryUpsertRequest request) {
        String categoryId = firstText(request.categoryId(), nextBusinessCode("MALL_CAT"));
        validateCategoryParent(categoryId, request.parentId());
        int affected = mallAdminMapper.upsertCategory(
                categoryId,
                trimToNull(request.parentId()),
                requireText(request.title(), "title"),
                trimToNull(request.iconUrl()),
                trimToNull(request.bannerUrl()),
                value(request.sortOrder()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存商城分类失败");
        }
        return toCategoryView(resolveCategory(categoryId));
    }

    public MallAdminRecords.CategoryView operateCategory(String identity, MallAdminRecords.OperationRequest request) {
        CategoryRow row = resolveCategory(identity);
        String operation = normalizeOperation(request == null ? null : firstText(request.operationType(), request.operation(), request.action()), CATEGORY_OPERATIONS,
                "ADMIN_MALL_CATEGORY_OPERATION_INVALID", "分类操作类型不合法");
        validateCategoryOperation(row, operation);
        String publishStatus = switch (operation) {
            case "enable" -> "published";
            case "disable" -> "offline";
            case "archive", "deleteDraft" -> "archived";
            default -> throw new BizException("ADMIN_MALL_CATEGORY_OPERATION_INVALID", "分类操作类型不合法");
        };
        String operator = normalizeOperator(request == null ? null : request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        int affected = "deleteDraft".equals(operation)
                ? mallAdminMapper.updateCategoryDeleted(row.categoryId(), publishStatus, operator, now)
                : mallAdminMapper.updateCategoryStatus(row.categoryId(), publishStatus, operator, now);
        if (affected <= 0) {
            throw new BizException("ADMIN_MALL_CATEGORY_NOT_FOUND", "商城分类不存在");
        }
        if ("deleteDraft".equals(operation)) {
            return MallRuntimeSanitizer.sanitizeCategoryView(toCategoryView(row));
        }
        return toCategoryView(resolveCategory(row.categoryId()));
    }

    public PageResult<MallAdminRecords.RecommendationView> findRecommendations(String keyword, String publishStatus, String placement, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = mallAdminMapper.countRecommendations(trimToNull(keyword), normalizedPublishStatus, trimToNull(placement));
        List<MallAdminRecords.RecommendationView> list = mallAdminMapper.findRecommendationRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        trimToNull(placement),
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toRecommendationView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MallAdminRecords.RecommendationView upsertRecommendation(MallAdminRecords.RecommendationUpsertRequest request) {
        String poolId = firstText(request.poolId(), nextBusinessCode("MALL_POOL"));
        int affected = mallAdminMapper.upsertRecommendation(
                poolId,
                requireText(request.title(), "title"),
                requireText(request.placement(), "placement"),
                trimToNull(request.keyword()),
                requireText(request.sourceType(), "sourceType"),
                firstText(request.sourceRefType(), request.sourceType()),
                firstText(request.sourceRefId(), request.keyword()),
                writeJson(defaultList(request.sourceRefIds(), sourceRefIds(request.sourceRefId(), request.keyword())), List.of()),
                firstText(request.sourceRefLabel(), request.keyword()),
                writeJson(defaultList(request.linkedProductIds(), List.of()), List.of()),
                value(request.sortOrder()),
                parseApiTime(request.startAt()),
                parseApiTime(request.endAt()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存商城推荐失败");
        }
        return toRecommendationView(resolveRecommendation(poolId));
    }

    public PageResult<MallAdminRecords.GiftRuleView> findGiftRules(
            String keyword,
            String publishStatus,
            String conditionType,
            String startAt,
            String endAt,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        OffsetDateTime start = parseApiTime(startAt);
        OffsetDateTime endExclusive = parseApiTime(endAt);
        if (endExclusive != null) {
            endExclusive = endExclusive.plusMinutes(1);
        }
        long total = mallAdminMapper.countGiftRules(trimToNull(keyword), normalizedPublishStatus, trimToNull(conditionType), start, endExclusive);
        List<MallAdminRecords.GiftRuleView> list = mallAdminMapper.findGiftRuleRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        trimToNull(conditionType),
                        start,
                        endExclusive,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toGiftRuleView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MallAdminRecords.GiftRuleView upsertGiftRule(MallAdminRecords.GiftRuleUpsertRequest request) {
        String giftRuleId = firstText(request.giftRuleId(), nextBusinessCode("MALL_GIFT"));
        int affected = mallAdminMapper.upsertGiftRule(
                giftRuleId,
                requireText(request.title(), "title"),
                requireText(request.conditionType(), "conditionType"),
                request.thresholdAmount(),
                request.thresholdQuantity(),
                writeJson(defaultList(request.applicableProductIds(), List.of()), List.of()),
                writeJson(defaultList(request.giftProductIds(), List.of()), List.of()),
                writeJson(defaultList(request.couponTemplateIds(), List.of()), List.of()),
                Math.max(value(request.giftQuantity()), 1),
                Math.max(value(request.stockLimit()), 0),
                parseApiTime(request.startAt()),
                parseApiTime(request.endAt()),
                normalizePublishStatus(request.publishStatus()),
                writeJson(defaultList(request.channels(), List.of("miniProgram")), List.of("miniProgram")),
                parseApiTime(request.effectiveAt()),
                parseApiTime(request.expiredAt()),
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new IllegalStateException("保存商城赠品规则失败");
        }
        return toGiftRuleView(resolveGiftRule(giftRuleId));
    }

    public MallAdminRecords.GiftRuleView updateGiftRuleStatus(String identity, MallAdminRecords.ProductStatusUpdateRequest request) {
        GiftRuleRow row = resolveGiftRule(identity);
        String publishStatus = StringUtils.hasText(request.publishStatus())
                ? normalizePublishStatus(request.publishStatus())
                : row.publishStatus();
        int affected = mallAdminMapper.updateGiftRuleStatus(
                row.giftRuleId(),
                publishStatus,
                normalizeOperator(request.operator()),
                OffsetDateTime.now()
        );
        if (affected <= 0) {
            throw new BizException("ADMIN_MALL_GIFT_RULE_NOT_FOUND", "商城赠品规则不存在");
        }
        return toGiftRuleView(resolveGiftRule(row.giftRuleId()));
    }

    public PageResult<MallAdminRecords.InventoryRecordView> findInventory(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = mallAdminMapper.countInventoryRows(trimToNull(keyword), normalizedPublishStatus);
        List<MallAdminRecords.InventoryRecordView> list = mallAdminMapper.findInventoryRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        window.limit(),
                        window.offset()
                )
                .stream()
                .map(this::toInventoryView)
                .toList();
        return new PageResult<>(total, list);
    }

    public MallAdminRecords.InventoryRecordView updateInventory(String identity, MallAdminRecords.InventoryUpdateRequest request) {
        SkuRow sku = mallAdminMapper.findSkuRowByInventoryId(requireText(identity, "inventoryId"));
        if (sku == null) {
            throw new BizException("ADMIN_MALL_INVENTORY_NOT_FOUND", "商城库存记录不存在");
        }
        String operator = normalizeOperator(request.operator());
        OffsetDateTime now = OffsetDateTime.now();
        MallAdminRecords.ShippingRule shippingRule = readObject(sku.shippingRule(), SHIPPING_RULE_TYPE, defaultShippingRule());
        String warehouseId = normalizeWarehouseId(defaultText(request.warehouseId(), sku.warehouseId()));
        String channel = defaultText(request.channel(), sku.channel());
        long price = request.price() == null ? sku.price() : request.price();
        int stock = request.stock() == null ? sku.stock() : Math.max(request.stock(), 0);
        int totalStock = request.totalStock() == null ? sku.totalStock() : Math.max(request.totalStock(), stock);
        int safetyStock = request.safetyStock() == null ? sku.safetyStock() : Math.max(request.safetyStock(), 0);
        String saleStatus = normalizeSaleStatus(defaultText(request.saleStatus(), sku.saleStatus()));
        String shippingMode = normalizeShippingMode(defaultText(request.shippingMode(), shippingRule.shippingMode()));
        long freightAmount = request.freightAmount() == null ? shippingRule.freightAmount() : request.freightAmount();
        Long freeShippingThreshold = request.freeShippingThreshold() == null ? shippingRule.freeShippingThreshold() : request.freeShippingThreshold();
        String pickupStoreId = firstText(request.pickupStoreId(), shippingRule.pickupStoreId());
        List<String> supportedRegions = defaultList(request.supportedRegionKeywords(), shippingRule.supportedRegionKeywords());
        List<String> unsupportedRegions = defaultList(request.unsupportedRegionKeywords(), shippingRule.unsupportedRegionKeywords());
        String reasonText = firstText(request.reasonText(), shippingRule.reasonText());
        mallAdminMapper.upsertInventory(
                identity,
                sku.spuId(),
                sku.skuId(),
                warehouseId,
                channel,
                price,
                stock,
                totalStock,
                sku.soldStock(),
                sku.lockedStock(),
                safetyStock,
                saleStatus,
                shippingMode,
                freightAmount,
                freeShippingThreshold,
                pickupStoreId,
                writeJson(supportedRegions, List.of()),
                writeJson(unsupportedRegions, List.of()),
                reasonText,
                operator,
                now
        );
        updateSkuSnapshot(sku, price, stock, totalStock, safetyStock, warehouseId, channel, saleStatus, operator, now);
        InventoryRow row = mallAdminMapper.findInventoryRowById(identity);
        if (row == null) {
            throw new IllegalStateException("保存商城库存后无法读取");
        }
        return toInventoryView(row);
    }

    public List<MallAdminRecords.TicketProductOption> ticketProductOptions(String keyword, int limit) {
        return mallAdminMapper.findTicketProductOptions(trimToNull(keyword), Math.max(1, Math.min(limit, 100)))
                .stream()
                .map(row -> new MallAdminRecords.TicketProductOption(
                        row.productCode(),
                        row.title(),
                        row.productType(),
                        row.publishStatus(),
                        row.minPrice(),
                        row.maxPrice(),
                        readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                        formatTime(row.updatedAt())
                ))
                .toList();
    }

    private void addPublishCheck(
            List<MallAdminRecords.PublishCheckItem> items,
            String key,
            String name,
            boolean passed,
            String reason,
            String targetPath,
            String severity,
            String actionHint
    ) {
        items.add(new MallAdminRecords.PublishCheckItem(
                key,
                name,
                passed,
                passed ? null : reason,
                targetPath,
                passed ? "info" : severity,
                passed ? null : actionHint
        ));
    }

    private void validateProductOperation(ProductRow row, String operation) {
        switch (operation) {
            case "submitReview" -> requireProductStatus(row.publishStatus(), operation, "draft", "offline");
            case "publish" -> requireProductStatus(row.publishStatus(), operation, "draft", "pendingReview", "offline");
            case "offline" -> requireProductStatus(row.publishStatus(), operation, "pendingReview", "published");
            case "archive" -> requireProductStatus(row.publishStatus(), operation, "draft", "offline");
            case "deleteDraft" -> requireProductStatus(row.publishStatus(), operation, "draft");
            default -> throw new BizException("ADMIN_MALL_PRODUCT_OPERATION_INVALID", "商品操作类型不合法");
        }
        if (("archive".equals(operation) || "deleteDraft".equals(operation)) && hasProductReferences(row)) {
            throw new BizException("ADMIN_MALL_PRODUCT_DELETE_DRAFT_REFERENCED", "商品存在库存、推荐或赠品引用，不能删除或归档");
        }
    }

    private void requireProductStatus(String publishStatus, String operation, String... allowed) {
        for (String status : allowed) {
            if (sameText(status, publishStatus)) {
                return;
            }
        }
        throw new BizException("ADMIN_MALL_PRODUCT_STATUS_TRANSITION_INVALID", "当前商品状态不支持执行 " + operation);
    }

    private boolean hasProductReferences(ProductRow row) {
        MallAdminRecords.ProductView product = toProductView(row);
        if (product.skus() != null && product.skus().stream().anyMatch(sku -> sku.soldStock() > 0 || sku.lockedStock() > 0)) {
            return true;
        }
        Set<String> productIds = businessIds(row.spuId(), row.productCode());
        for (RecommendationRow recommendation : mallAdminMapper.findRecommendationRows(null, null, null, 10_000, 0)) {
            if (containsAny(readList(recommendation.linkedProductIds(), STRING_LIST_TYPE, List.of()), productIds)
                    || productIds.contains(trimToNull(recommendation.sourceRefId()))
                    || containsAny(readList(recommendation.sourceRefIds(), STRING_LIST_TYPE, List.of()), productIds)) {
                return true;
            }
        }
        for (GiftRuleRow gift : mallAdminMapper.findGiftRuleRows(null, null, null, null, null, 10_000, 0)) {
            if (containsAny(readList(gift.applicableProductIds(), STRING_LIST_TYPE, List.of()), productIds)
                    || containsAny(readList(gift.giftProductIds(), STRING_LIST_TYPE, List.of()), productIds)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPublishedCategory(MallAdminRecords.ProductView product) {
        if (product.categoryIds() == null || product.categoryIds().isEmpty()) {
            return false;
        }
        for (String categoryId : product.categoryIds()) {
            String normalizedCategoryId = trimToNull(categoryId);
            if (normalizedCategoryId == null) {
                continue;
            }
            CategoryRow row = mallAdminMapper.findCategoryRowByIdentity(normalizedCategoryId);
            if (row != null && "published".equals(row.publishStatus())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasProductDetail(MallAdminRecords.ProductView product) {
        return StringUtils.hasText(product.detailHtml())
                || (product.detailImages() != null && !product.detailImages().isEmpty());
    }

    private boolean hasValidSku(MallAdminRecords.ProductView product) {
        return product.skus() != null
                && product.skus().stream().anyMatch(sku -> StringUtils.hasText(sku.skuId()) && sku.price() >= 0);
    }

    private boolean hasAvailableStock(MallAdminRecords.ProductView product) {
        if (product.skus() == null || product.skus().isEmpty()) {
            return false;
        }
        return product.skus().stream().anyMatch(sku ->
                sku.totalStock() > 0
                        && Math.max(sku.stock() - sku.lockedStock(), 0) > 0
                        && !"soldOut".equals(sku.saleStatus()));
    }

    private boolean hasDeliveryConfig(MallAdminRecords.ProductView product) {
        MallAdminRecords.ShippingRule rule = product.shippingRule();
        if (rule == null) {
            return false;
        }
        String mode = defaultText(rule.shippingMode(), "express");
        if ("none".equals(mode)) {
            return true;
        }
        if (!"express".equals(mode)) {
            return false;
        }
        return StringUtils.hasText(rule.deliveryTemplateId());
    }

    private boolean hasValidTicketLink(MallAdminRecords.ProductView product) {
        String productType = defaultText(product.productType(), "normal");
        if (!productType.toLowerCase().contains("ticket")) {
            return true;
        }
        return product.ticketProductCodes() != null && !product.ticketProductCodes().isEmpty();
    }

    private boolean hasAfterSaleRule(MallAdminRecords.ProductView product) {
        return !product.canAfterSale() || StringUtils.hasText(product.afterSaleRule());
    }

    private boolean hasMiniProgramChannel(MallAdminRecords.ProductView product) {
        return product.channels() != null && product.channels().contains("miniProgram");
    }

    private void validateCategoryParent(String categoryId, String parentId) {
        String normalizedParentId = trimToNull(parentId);
        if (normalizedParentId == null) {
            return;
        }
        if (sameText(categoryId, normalizedParentId)) {
            throw new BizException("ADMIN_MALL_CATEGORY_PARENT_SELF_INVALID", "分类不能挂到自身");
        }
        CategoryRow parent = mallAdminMapper.findCategoryRowByIdentity(normalizedParentId);
        if (parent == null || "archived".equals(parent.publishStatus())) {
            throw new BizException("ADMIN_MALL_CATEGORY_PARENT_NOT_FOUND", "父分类不存在或已归档");
        }
        if (sameText(categoryId, parent.categoryId())) {
            throw new BizException("ADMIN_MALL_CATEGORY_PARENT_SELF_INVALID", "分类不能挂到自身");
        }
        if (isCategoryDescendant(parent.categoryId(), categoryId)) {
            throw new BizException("ADMIN_MALL_CATEGORY_PARENT_DESCENDANT_INVALID", "分类不能挂到自己的子孙节点");
        }
    }

    private void validateCategoryOperation(CategoryRow row, String operation) {
        switch (operation) {
            case "enable" -> validateCategoryParent(row.categoryId(), row.parentId());
            case "disable" -> {
            }
            case "archive" -> ensureCategoryNoReferences(row);
            case "deleteDraft" -> {
                if (!"draft".equals(row.publishStatus())) {
                    throw new BizException("ADMIN_MALL_CATEGORY_OPERATION_INVALID", "只有草稿分类可以删除");
                }
                ensureCategoryNoReferences(row);
            }
            default -> throw new BizException("ADMIN_MALL_CATEGORY_OPERATION_INVALID", "分类操作类型不合法");
        }
    }

    private void ensureCategoryNoReferences(CategoryRow row) {
        if (hasCategoryChildren(row.categoryId()) || row.linkedProductCount() > 0 || hasCategoryRecommendationReferences(row.categoryId())) {
            throw new BizException("ADMIN_MALL_CATEGORY_DELETE_DRAFT_REFERENCED", "分类存在子分类、商品或推荐引用，不能删除或归档");
        }
    }

    private boolean hasCategoryChildren(String categoryId) {
        for (CategoryRow row : mallAdminMapper.findCategoryRows(null, null, 10_000, 0)) {
            if (sameText(categoryId, row.parentId())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasCategoryRecommendationReferences(String categoryId) {
        Set<String> categoryIds = businessIds(categoryId);
        for (RecommendationRow recommendation : mallAdminMapper.findRecommendationRows(null, null, null, 10_000, 0)) {
            if (categoryIds.contains(trimToNull(recommendation.sourceRefId()))
                    || containsAny(readList(recommendation.sourceRefIds(), STRING_LIST_TYPE, List.of()), categoryIds)
                    || ("category".equals(recommendation.sourceType()) && categoryIds.contains(trimToNull(recommendation.keyword())))) {
                return true;
            }
        }
        return false;
    }

    private boolean isCategoryDescendant(String candidateCategoryId, String ancestorCategoryId) {
        Set<String> seen = new LinkedHashSet<>();
        String current = trimToNull(candidateCategoryId);
        while (current != null && seen.add(current)) {
            if (sameText(current, ancestorCategoryId)) {
                return true;
            }
            CategoryRow row = mallAdminMapper.findCategoryRowByIdentity(current);
            current = row == null ? null : trimToNull(row.parentId());
        }
        return false;
    }

    private Set<String> businessIds(String... values) {
        Set<String> ids = new LinkedHashSet<>();
        for (String value : values) {
            String normalized = trimToNull(value);
            if (normalized != null) {
                ids.add(normalized);
            }
        }
        return ids;
    }

    private boolean containsAny(List<String> values, Set<String> expected) {
        if (values == null || values.isEmpty() || expected.isEmpty()) {
            return false;
        }
        for (String value : values) {
            if (expected.contains(trimToNull(value))) {
                return true;
            }
        }
        return false;
    }

    private boolean isActiveRule(String publishStatus) {
        return !"offline".equals(publishStatus) && !"archived".equals(publishStatus);
    }

    private boolean sameText(String left, String right) {
        String normalizedLeft = trimToNull(left);
        String normalizedRight = trimToNull(right);
        return normalizedLeft != null && normalizedLeft.equals(normalizedRight);
    }

    private boolean timeOverlaps(
            OffsetDateTime leftStart,
            OffsetDateTime leftEnd,
            OffsetDateTime rightStart,
            OffsetDateTime rightEnd
    ) {
        return (leftEnd == null || rightStart == null || !leftEnd.isBefore(rightStart))
                && (rightEnd == null || leftStart == null || !rightEnd.isBefore(leftStart));
    }

    private boolean matchesConflictKeyword(MallAdminRecords.RuleConflictRecord conflict, String keyword) {
        if (keyword == null) {
            return true;
        }
        return conflict.conflictId().contains(keyword)
                || conflict.ruleTitle().contains(keyword)
                || conflict.conflictReason().contains(keyword);
    }

    private MallAdminRecords.AuditRecord buildProductStatusAuditRecord(
            ProductRow row,
            String publishStatus,
            String saleStatus,
            String operator,
            OffsetDateTime now,
            String reasonText
    ) {
        return new MallAdminRecords.AuditRecord(
                "MALL_AUDIT_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                buildProductStatusAuditAction(row, publishStatus, saleStatus),
                operator,
                formatTime(now),
                buildProductStatusAuditRemark(row, publishStatus, saleStatus, reasonText)
        );
    }

    private String buildProductStatusAuditAction(ProductRow row, String publishStatus, String saleStatus) {
        if (!sameText(row.saleStatus(), saleStatus)) {
            if ("offSale".equals(saleStatus)) {
                return "下架商品";
            }
            if ("onSale".equals(saleStatus)) {
                return "上架商品";
            }
            return "变更售卖状态";
        }
        if (!sameText(row.publishStatus(), publishStatus)) {
            return "变更发布状态";
        }
        return "更新商品状态";
    }

    private String buildProductStatusAuditRemark(ProductRow row, String publishStatus, String saleStatus, String reasonText) {
        List<String> segments = new ArrayList<>();
        if (!sameText(row.publishStatus(), publishStatus)) {
            segments.add("发布状态：" + defaultText(row.publishStatus(), "draft") + " -> " + publishStatus);
        }
        if (!sameText(row.saleStatus(), saleStatus)) {
            segments.add("售卖状态：" + defaultText(row.saleStatus(), "offSale") + " -> " + saleStatus);
        }
        if (StringUtils.hasText(reasonText)) {
            segments.add("原因：" + reasonText);
        }
        if (segments.isEmpty()) {
            return "管理后台同步商城商品状态";
        }
        return String.join("；", segments);
    }

    private boolean matchesRecommendationConflict(
            String sourceType,
            String keyword,
            Set<String> linkedProductIds,
            RecommendationRow row
    ) {
        if (!sameText(sourceType, row.sourceType())) {
            return false;
        }
        return switch (sourceType) {
            case "manual" -> hasIntersection(linkedProductIds, normalizeConflictIds(readList(row.linkedProductIds(), STRING_LIST_TYPE, List.of())));
            case "search", "coupon", "category" -> sameText(keyword, row.keyword());
            default -> false;
        };
    }

    private String buildRecommendationConflictReason(
            String sourceType,
            String keyword,
            Set<String> linkedProductIds,
            RecommendationRow row
    ) {
        return switch (sourceType) {
            case "manual" -> "推荐位 " + row.placement() + " 在投放时间内存在商品池重叠，冲突规则：" + row.title()
                    + "，重叠商品数至少 " + overlapCount(linkedProductIds, normalizeConflictIds(readList(row.linkedProductIds(), STRING_LIST_TYPE, List.of()))) + " 个";
            case "search" -> "推荐位 " + row.placement() + " 的热搜词 “" + defaultText(keyword, row.keyword()) + "” 已被规则 " + row.title() + " 占用";
            case "coupon" -> "推荐位 " + row.placement() + " 的优惠券来源标识 “" + defaultText(keyword, row.keyword()) + "” 与规则 " + row.title() + " 重叠";
            case "category" -> "推荐位 " + row.placement() + " 的分类来源标识 “" + defaultText(keyword, row.keyword()) + "” 与规则 " + row.title() + " 重叠";
            default -> "推荐位规则与 " + row.title() + " 存在冲突";
        };
    }

    private String buildGiftConflictReason(Set<String> giftProductIds, Set<String> existingGiftProductIds, GiftRuleRow row) {
        if (hasIntersection(giftProductIds, existingGiftProductIds)) {
            return "同一触发条件下，适用商品和赠品商品在有效期内都与规则 " + row.title() + " 重叠";
        }
        return "同一触发条件下，适用商品在有效期内与规则 " + row.title() + " 重叠";
    }

    private PageResult<MallAdminRecords.RuleConflictRecord> pageConflicts(
            List<MallAdminRecords.RuleConflictRecord> conflicts,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        int from = Math.min(window.offset(), conflicts.size());
        int to = Math.min(from + window.limit(), conflicts.size());
        return new PageResult<>(conflicts.size(), conflicts.subList(from, to));
    }

    private boolean isSameBusinessIdentity(String expected, String actual) {
        return sameText(expected, actual);
    }

    private Set<String> normalizeConflictIds(List<String> values) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        if (values == null) {
            return normalized;
        }
        for (String value : values) {
            String item = trimToNull(value);
            if (item != null) {
                normalized.add(item);
            }
        }
        return normalized;
    }

    private boolean hasIntersection(Set<String> left, Set<String> right) {
        if (left == null || right == null || left.isEmpty() || right.isEmpty()) {
            return false;
        }
        for (String item : left) {
            if (right.contains(item)) {
                return true;
            }
        }
        return false;
    }

    private int overlapCount(Set<String> left, Set<String> right) {
        if (left == null || right == null || left.isEmpty() || right.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String item : left) {
            if (right.contains(item)) {
                count++;
            }
        }
        return count;
    }

    private void persistSkus(String spuId, String operator, OffsetDateTime now, List<MallAdminRecords.Sku> skus) {
        mallAdminMapper.deleteProductSkus(spuId, operator, now);
        for (MallAdminRecords.Sku sku : skus) {
            mallAdminMapper.upsertSku(
                    spuId,
                    requireText(sku.skuId(), "skus.skuId"),
                    defaultText(sku.skuCode(), sku.skuId()),
                    writeJson(defaultMap(sku.optionIds()), Map.of()),
                    defaultText(sku.skuText(), sku.skuId()),
                    trimToNull(sku.imageUrl()),
                    sku.price(),
                    sku.marketPrice(),
                    sku.costPrice(),
                    Math.max(sku.stock(), 0),
                    Math.max(sku.totalStock(), sku.stock()),
                    Math.max(sku.soldStock(), 0),
                    Math.max(sku.lockedStock(), 0),
                    Math.max(sku.safetyStock(), 0),
                    trimToNull(sku.barcode()),
                    sku.weight(),
                    trimToNull(sku.volumeText()),
                    trimToNull(sku.giftText()),
                    sku.limitPerOrder(),
                    parseApiTime(sku.preSaleShipAt()),
                    normalizeWarehouseId(sku.warehouseId()),
                    defaultText(sku.channel(), "miniProgram"),
                    normalizeSaleStatus(defaultText(sku.saleStatus(), "offSale")),
                    operator,
                    now
            );
        }
    }

    private void updateSkuSnapshot(
            SkuRow sku,
            long price,
            int stock,
            int totalStock,
            int safetyStock,
            String warehouseId,
            String channel,
            String saleStatus,
            String operator,
            OffsetDateTime now
    ) {
        ProductRow product = resolveProduct(sku.spuId());
        List<MallAdminRecords.Sku> skus = new ArrayList<>(readList(product.skus(), SKU_LIST_TYPE, List.of()));
        List<MallAdminRecords.Sku> updated = new ArrayList<>();
        for (MallAdminRecords.Sku item : skus) {
            if (!item.skuId().equals(sku.skuId())) {
                updated.add(item);
                continue;
            }
            updated.add(new MallAdminRecords.Sku(
                    item.skuId(),
                    item.skuCode(),
                    item.optionIds(),
                    item.skuText(),
                    item.imageUrl(),
                    price,
                    item.marketPrice(),
                    item.costPrice(),
                    stock,
                    totalStock,
                    item.soldStock(),
                    item.lockedStock(),
                    safetyStock,
                    item.barcode(),
                    item.weight(),
                    item.volumeText(),
                    item.giftText(),
                    item.limitPerOrder(),
                    item.preSaleShipAt(),
                    warehouseId,
                    channel,
                    saleStatus
            ));
        }
        mallAdminMapper.updateProductSkus(product.spuId(), writeJson(updated, List.of()), operator, now);
        persistSkus(product.spuId(), operator, now, updated);
    }

    private MallAdminRecords.ProductView toProductView(ProductRow row) {
        return MallRuntimeSanitizer.sanitizeProductView(new MallAdminRecords.ProductView(
                row.spuId(),
                row.productCode(),
                row.title(),
                row.subtitle(),
                readList(row.categoryIds(), STRING_LIST_TYPE, List.of()),
                row.brandName(),
                row.characterName(),
                row.merchantId(),
                row.merchantName(),
                row.productType(),
                row.businessScope(),
                row.linkedBizId(),
                row.linkedBizTitle(),
                row.linkedBizRuleText(),
                readList(row.memberLevelCodes(), STRING_LIST_TYPE, List.of()),
                row.pointsPrice(),
                row.shelfStatus(),
                readList(row.healthFlags(), STRING_LIST_TYPE, List.of()),
                readList(row.fulfillmentMethods(), STRING_LIST_TYPE, List.of()),
                readList(row.tags(), STRING_LIST_TYPE, List.of()),
                row.salesText(),
                row.salesCount(),
                row.minPrice(),
                row.maxPrice(),
                row.marketMinPrice(),
                row.marketMaxPrice(),
                row.saleStatus(),
                formatTime(row.saleStartAt()),
                formatTime(row.saleEndAt()),
                row.mainImageUrl(),
                readList(row.galleryImages(), IMAGE_LIST_TYPE, List.of()),
                readList(row.detailImages(), IMAGE_LIST_TYPE, List.of()),
                row.detailHtml(),
                row.shareTitle(),
                row.shareImageUrl(),
                row.servicePhone(),
                readObject(row.paramGroups(), STRING_MAP_TYPE, Map.of()),
                row.limitPerOrder(),
                row.limitPerMember(),
                row.canRefund(),
                row.canAfterSale(),
                row.afterSaleRule(),
                readList(row.couponIds(), STRING_LIST_TYPE, List.of()),
                row.promotionText(),
                readList(row.recommendProductIds(), STRING_LIST_TYPE, List.of()),
                readList(row.specGroups(), SPEC_GROUP_LIST_TYPE, List.of()),
                readList(row.skus(), SKU_LIST_TYPE, List.of()),
                readObject(row.shippingRule(), SHIPPING_RULE_TYPE, defaultShippingRule()),
                readList(row.auditRecords(), AUDIT_LIST_TYPE, List.of()),
                readList(row.ticketProductCodes(), STRING_LIST_TYPE, List.of()),
                readList(row.ticketBundleRules(), TICKET_BUNDLE_RULE_LIST_TYPE, List.of()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        ));
    }

    private MallAdminRecords.CategoryView toCategoryView(CategoryRow row) {
        return MallRuntimeSanitizer.sanitizeCategoryView(new MallAdminRecords.CategoryView(
                row.categoryId(),
                row.parentId(),
                row.title(),
                row.iconUrl(),
                row.bannerUrl(),
                row.sortOrder(),
                row.linkedProductCount(),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        ));
    }

    private MallAdminRecords.RecommendationView toRecommendationView(RecommendationRow row) {
        return MallRuntimeSanitizer.sanitizeRecommendationView(new MallAdminRecords.RecommendationView(
                row.poolId(),
                row.title(),
                row.placement(),
                row.keyword(),
                row.sourceType(),
                row.sourceRefType(),
                row.sourceRefId(),
                readList(row.sourceRefIds(), STRING_LIST_TYPE, List.of()),
                row.sourceRefLabel(),
                readList(row.linkedProductIds(), STRING_LIST_TYPE, List.of()),
                row.sortOrder(),
                formatTime(row.startAt()),
                formatTime(row.endAt()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        ));
    }

    private MallAdminRecords.GiftRuleView toGiftRuleView(GiftRuleRow row) {
        return MallRuntimeSanitizer.sanitizeGiftRuleView(new MallAdminRecords.GiftRuleView(
                row.giftRuleId(),
                row.title(),
                row.conditionType(),
                row.thresholdAmount(),
                row.thresholdQuantity(),
                readList(row.applicableProductIds(), STRING_LIST_TYPE, List.of()),
                readList(row.giftProductIds(), STRING_LIST_TYPE, List.of()),
                readList(row.couponTemplateIds(), STRING_LIST_TYPE, List.of()),
                row.giftQuantity(),
                row.stockLimit(),
                row.issuedCount(),
                row.lockedCount(),
                remainingGiftCount(row),
                giftUnavailableReason(row),
                formatTime(row.startAt()),
                formatTime(row.endAt()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        ));
    }

    private MallAdminRecords.InventoryRecordView toInventoryView(InventoryRow row) {
        return MallRuntimeSanitizer.sanitizeInventoryRecordView(new MallAdminRecords.InventoryRecordView(
                row.inventoryId(),
                row.spuId(),
                row.skuId(),
                row.productTitle(),
                row.skuText(),
                row.warehouseId(),
                warehouseName(row.warehouseId()),
                row.channel(),
                row.price(),
                row.stock(),
                row.totalStock(),
                row.soldStock(),
                row.lockedStock(),
                row.safetyStock(),
                row.saleStatus(),
                row.shippingMode(),
                row.freightAmount(),
                row.freeShippingThreshold(),
                row.pickupStoreId(),
                readList(row.supportedRegionKeywords(), STRING_LIST_TYPE, List.of()),
                readList(row.unsupportedRegionKeywords(), STRING_LIST_TYPE, List.of()),
                row.reasonText(),
                row.operator(),
                formatTime(row.updatedAt())
        ));
    }

    private ProductRow resolveProduct(String identity) {
        ProductRow row = mallAdminMapper.findProductRowByIdentity(requireText(identity, "productId"));
        if (row == null) {
            throw new BizException("ADMIN_MALL_PRODUCT_NOT_FOUND", "商城商品不存在");
        }
        return row;
    }

    private CategoryRow resolveCategory(String identity) {
        CategoryRow row = mallAdminMapper.findCategoryRowByIdentity(requireText(identity, "categoryId"));
        if (row == null) {
            throw new BizException("ADMIN_MALL_CATEGORY_NOT_FOUND", "商城分类不存在");
        }
        return row;
    }

    private RecommendationRow resolveRecommendation(String identity) {
        RecommendationRow row = mallAdminMapper.findRecommendationRowByIdentity(requireText(identity, "poolId"));
        if (row == null) {
            throw new BizException("ADMIN_MALL_RECOMMENDATION_NOT_FOUND", "商城推荐不存在");
        }
        return row;
    }

    private GiftRuleRow resolveGiftRule(String identity) {
        GiftRuleRow row = mallAdminMapper.findGiftRuleRowByIdentity(requireText(identity, "giftRuleId"));
        if (row == null) {
            throw new BizException("ADMIN_MALL_GIFT_RULE_NOT_FOUND", "商城赠品规则不存在");
        }
        return row;
    }

    private List<MallAdminRecords.Sku> normalizeSkus(String spuId, List<MallAdminRecords.Sku> skus) {
        if (skus == null || skus.isEmpty()) {
            return List.of(new MallAdminRecords.Sku(
                    spuId + "_standard",
                    spuId + "_standard",
                    Map.of(),
                    "标准规格",
                    null,
                    0,
                    null,
                    null,
                    0,
                    0,
                    0,
                    0,
                    0,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    "parkStore",
                    "miniProgram",
                    "offSale"
            ));
        }
        List<MallAdminRecords.Sku> normalized = new ArrayList<>();
        int index = 1;
        for (MallAdminRecords.Sku sku : skus) {
            String skuId = firstText(sku.skuId(), spuId + "_sku_" + index);
            normalized.add(new MallAdminRecords.Sku(
                    skuId,
                    firstText(sku.skuCode(), skuId),
                    defaultMap(sku.optionIds()),
                    defaultText(sku.skuText(), skuId),
                    trimToNull(sku.imageUrl()),
                    sku.price(),
                    sku.marketPrice(),
                    sku.costPrice(),
                    Math.max(sku.stock(), 0),
                    Math.max(sku.totalStock(), sku.stock()),
                    Math.max(sku.soldStock(), 0),
                    Math.max(sku.lockedStock(), 0),
                    Math.max(sku.safetyStock(), 0),
                    trimToNull(sku.barcode()),
                    sku.weight(),
                    trimToNull(sku.volumeText()),
                    trimToNull(sku.giftText()),
                    sku.limitPerOrder(),
                    sku.preSaleShipAt(),
                    normalizeWarehouseId(sku.warehouseId()),
                    defaultText(sku.channel(), "miniProgram"),
                    normalizeSaleStatus(defaultText(sku.saleStatus(), "offSale"))
            ));
            index++;
        }
        return normalized;
    }

    private MallAdminRecords.ShippingRule normalizeShippingRule(MallAdminRecords.ShippingRule shippingRule, String productType) {
        MallAdminRecords.ShippingRule fallback = defaultShippingRule();
        if (shippingRule == null) {
            return "virtual".equals(productType) ? noShippingRule() : fallback;
        }
        String shippingMode = normalizeShippingMode(defaultText(shippingRule.shippingMode(), fallback.shippingMode()));
        return new MallAdminRecords.ShippingRule(
                shippingMode,
                shippingRule.freightAmount(),
                shippingRule.freeShippingThreshold(),
                "express".equals(shippingMode) ? trimToNull(shippingRule.deliveryTemplateId()) : null,
                defaultList(shippingRule.supportedRegionKeywords(), List.of()),
                defaultList(shippingRule.unsupportedRegionKeywords(), List.of()),
                "pickup".equals(shippingMode) ? trimToNull(shippingRule.pickupStoreId()) : null,
                "pickup".equals(shippingMode) ? defaultList(shippingRule.pickupPointIds(), List.of()) : List.of(),
                trimToNull(shippingRule.reasonText())
        );
    }

    private MallAdminRecords.ShippingRule defaultShippingRule() {
        return new MallAdminRecords.ShippingRule("express", 0, null, null, List.of(), List.of(), null, List.of(), null);
    }

    private MallAdminRecords.ShippingRule noShippingRule() {
        return new MallAdminRecords.ShippingRule("none", 0, null, null, List.of(), List.of(), null, List.of(), null);
    }

    private List<String> sourceRefIds(String sourceRefId, String keyword) {
        String value = firstText(sourceRefId, keyword);
        return value == null ? List.of() : List.of(value);
    }

    private int remainingGiftCount(GiftRuleRow row) {
        if (row.stockLimit() <= 0) {
            return 0;
        }
        return Math.max(row.stockLimit() - row.issuedCount() - row.lockedCount(), 0);
    }

    private String giftUnavailableReason(GiftRuleRow row) {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        if (!"published".equals(row.publishStatus())) {
            return "赠品规则未启用";
        }
        if (row.effectiveAt() != null && row.effectiveAt().isAfter(now)) {
            return "赠品规则尚未生效";
        }
        if (row.expiredAt() != null && row.expiredAt().isBefore(now)) {
            return "赠品规则已过期";
        }
        if (row.stockLimit() > 0 && remainingGiftCount(row) <= 0) {
            return "赠品库存已用尽";
        }
        return null;
    }

    private List<String> normalizeTicketProductCodes(List<String> productCodes, List<MallAdminRecords.TicketBundleRule> rules) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        if (productCodes != null) {
            for (String productCode : productCodes) {
                String value = trimToNull(productCode);
                if (value != null) {
                    normalized.add(value);
                }
            }
        }
        if (rules != null) {
            for (MallAdminRecords.TicketBundleRule rule : rules) {
                String value = trimToNull(rule.ticketProductCode());
                if (value != null) {
                    normalized.add(value);
                }
            }
        }
        return List.copyOf(normalized);
    }

    private void validateTicketProducts(List<String> productCodes) {
        if (productCodes.isEmpty()) {
            return;
        }
        int count = mallAdminMapper.countExistingTicketProducts(productCodes);
        if (count != productCodes.size()) {
            throw new BizException("ADMIN_MALL_TICKET_LINK_INVALID", "关联票务商品不存在或已删除");
        }
    }

    private String writeJson(Object value, Object defaultValue) {
        try {
            return objectMapper.writeValueAsString(value == null ? defaultValue : value);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_MALL_JSON_INVALID", "商城配置 JSON 字段不合法");
        }
    }

    private <T> List<T> readList(String value, TypeReference<List<T>> type, List<T> defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            List<T> list = objectMapper.readValue(value, type);
            return list == null ? defaultValue : list;
        } catch (Exception exception) {
            log.warn("解析商城 JSON 列表失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private <T> T readObject(String value, TypeReference<T> type, T defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            T object = objectMapper.readValue(value, type);
            return object == null ? defaultValue : object;
        } catch (Exception exception) {
            log.warn("解析商城 JSON 对象失败 message={}", exception.getMessage());
            return defaultValue;
        }
    }

    private String normalizeProductType(String value) {
        String normalized = switch (defaultText(value, "normal")) {
            case "physical" -> "normal";
            case "pointsExchange" -> "exchange";
            case "ticketLinked", "hotelLinked", "memberBenefit" -> "virtual";
            default -> defaultText(value, "normal");
        };
        if (!PRODUCT_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_PRODUCT_TYPE_INVALID", "productType 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalProductType(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        // 支持逗号多值（如 virtual,gift），供管理端业务分组一次过滤多个商品类型。
        return Arrays.stream(value.split(","))
                .map(this::normalizeProductType)
                .distinct()
                .collect(Collectors.joining(","));
    }

    private String normalizeBusinessScope(String value) {
        String normalized = defaultText(value, "mall");
        if (!BUSINESS_SCOPES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_BUSINESS_SCOPE_INVALID", "businessScope 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalBusinessScope(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeBusinessScope(value);
    }

    private String inferBusinessScope(String productType) {
        return "gift".equals(productType) ? "marketing" : "mall";
    }

    private String normalizeShelfStatus(String value, String publishStatus, String saleStatus) {
        String normalized = StringUtils.hasText(value)
                ? value.trim()
                : inferShelfStatus(publishStatus, saleStatus);
        if (!SHELF_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_SHELF_STATUS_INVALID", "shelfStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalShelfStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        if (!SHELF_STATUSES.contains(value.trim())) {
            throw new BizException("ADMIN_MALL_SHELF_STATUS_INVALID", "shelfStatus 不合法");
        }
        return value.trim();
    }

    private String inferShelfStatus(String publishStatus, String saleStatus) {
        if ("published".equals(publishStatus) && "onSale".equals(saleStatus)) {
            return "configured";
        }
        if ("pendingReview".equals(publishStatus) || "published".equals(publishStatus)) {
            return "partial";
        }
        return "missing";
    }

    private String normalizeOptionalHealthFlag(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        String normalized = value.trim();
        // notReady 表示健康标记不含 ready 的待完善商品，供管理端业务分组使用。
        if ("notReady".equalsIgnoreCase(normalized)) {
            return "notReady";
        }
        if (!HEALTH_FLAGS.contains(normalized)) {
            throw new BizException("ADMIN_MALL_HEALTH_FLAG_INVALID", "healthFlag 不合法");
        }
        return normalized;
    }

    private List<String> normalizeHealthFlags(
            List<String> requested,
            String mainImageUrl,
            List<MallAdminRecords.ImageAsset> galleryImages,
            List<MallAdminRecords.Sku> skus,
            String shelfStatus,
            MallAdminRecords.ShippingRule shippingRule,
            String productType
    ) {
        LinkedHashSet<String> flags = new LinkedHashSet<>();
        if (requested != null) {
            for (String flag : requested) {
                if (StringUtils.hasText(flag) && HEALTH_FLAGS.contains(flag.trim())) {
                    flags.add(flag.trim());
                }
            }
        }
        if (!StringUtils.hasText(mainImageUrl) && (galleryImages == null || galleryImages.isEmpty())) {
            flags.add("missingImage");
        }
        if (skus == null || skus.isEmpty()) {
            flags.add("missingSku");
        } else if (!"virtual".equals(productType) && skus.stream().allMatch(sku -> Math.max(sku.stock() - sku.lockedStock(), 0) <= 0)) {
            flags.add("missingStock");
        }
        if ("missing".equals(shelfStatus)) {
            flags.add("missingShelf");
        }
        if ("normal".equals(productType) && (shippingRule == null || "none".equals(shippingRule.shippingMode())
                || !StringUtils.hasText(shippingRule.deliveryTemplateId()))) {
            flags.add("missingDeliveryConfig");
        }
        if (flags.isEmpty()) {
            flags.add("ready");
        } else {
            flags.remove("ready");
        }
        return List.copyOf(flags);
    }

    private List<String> normalizeFulfillmentMethods(List<String> values, MallAdminRecords.ShippingRule shippingRule) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        if (values != null) {
            for (String value : values) {
                if (StringUtils.hasText(value) && FULFILLMENT_METHODS.contains(value.trim())) {
                    normalized.add(value.trim());
                }
            }
        }
        if (normalized.isEmpty()) {
            normalized.add("none".equals(shippingRule.shippingMode()) ? "none" : "express");
        }
        return List.copyOf(normalized);
    }

    private String normalizePublishStatus(String value) {
        String normalized = defaultText(value, "draft");
        if (!PUBLISH_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_PUBLISH_STATUS_INVALID", "publishStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalPublishStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizePublishStatus(value);
    }

    private String normalizeSaleStatus(String value) {
        String normalized = defaultText(value, "offSale");
        if (!SALE_STATUSES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_SALE_STATUS_INVALID", "saleStatus 不合法");
        }
        return normalized;
    }

    private String normalizeOptionalSaleStatus(String value) {
        if (!StringUtils.hasText(value) || "all".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return normalizeSaleStatus(value);
    }

    private String normalizeShippingMode(String value) {
        String normalized = defaultText(value, "express");
        if (!SHIPPING_MODES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_SHIPPING_MODE_INVALID", "shippingMode 不合法");
        }
        return normalized;
    }

    private String normalizeOperation(String value, Set<String> allowed, String code, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(code, message);
        }
        String normalized = value.trim();
        if (!allowed.contains(normalized)) {
            throw new BizException(code, message + "：" + value);
        }
        return normalized;
    }

    private String productOperationAction(String operation) {
        return switch (operation) {
            case "submitReview" -> "提交审核";
            case "publish" -> "发布商品";
            case "offline" -> "下架商品";
            case "archive" -> "归档商品";
            case "deleteDraft" -> "删除草稿";
            default -> "商品操作";
        };
    }

    private String normalizeWarehouseId(String value) {
        String normalized = defaultText(value, "parkStore");
        if (!WAREHOUSE_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_WAREHOUSE_INVALID", "warehouseId 不合法");
        }
        return normalized;
    }

    private OffsetDateTime parseApiTime(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed, API_TIME_FORMATTER).atZone(DEFAULT_ZONE).toOffsetDateTime();
            } catch (DateTimeParseException exception) {
                try {
                    return LocalDateTime.parse(trimmed, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                            .atZone(DEFAULT_ZONE)
                            .toOffsetDateTime();
                } catch (DateTimeParseException nested) {
                    throw new BizException("ADMIN_MALL_TIME_INVALID", "时间格式必须为 YYYY-MM-DD HH:mm 或 ISO-8601");
                }
            }
        }
    }

    private String formatTime(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZoneSameInstant(DEFAULT_ZONE).toLocalDateTime().format(API_TIME_FORMATTER);
    }

    private String normalizeOperator(String value) {
        return StringUtils.hasText(value) ? value.trim() : "system";
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_MALL_PARAM_INVALID", field + " 不能为空");
        }
        return value.trim();
    }

    private String nextBusinessCode(String prefix) {
        return prefix + "_" + LocalDateTime.now(DEFAULT_ZONE).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value.trim() : defaultValue;
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private long value(Long value) {
        return value == null ? 0L : value;
    }

    private int value(Integer value) {
        return value == null ? 0 : value;
    }

    private <T> List<T> defaultList(List<T> value, List<T> defaultValue) {
        return value == null || value.isEmpty() ? defaultValue : value;
    }

    private Map<String, String> defaultMap(Map<String, String> value) {
        return value == null ? Map.of() : value;
    }

    private String warehouseName(String warehouseId) {
        return switch (warehouseId) {
            case "centralWarehouse" -> "中央仓";
            case "hotelConcierge" -> "酒店礼宾部";
            case "pickupPoint" -> "园区自提点";
            default -> "园区门店";
        };
    }

    private PageWindow pageWindow(int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.max(1, Math.min(size, 200));
        return new PageWindow(normalizedSize, (normalizedPage - 1) * normalizedSize);
    }

    private record PageWindow(int limit, int offset) {
    }
}
