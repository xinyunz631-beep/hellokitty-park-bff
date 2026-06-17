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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 管理后台商城配置仓库。
 */
@Repository
public class MallAdminRepository {

    private static final Logger log = LoggerFactory.getLogger(MallAdminRepository.class);

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter API_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final Set<String> PRODUCT_TYPES = Set.of("normal", "exchange", "gift", "virtual");

    private static final Set<String> SALE_STATUSES = Set.of("onSale", "offSale", "soldOut", "preSale");

    private static final Set<String> PUBLISH_STATUSES = Set.of("draft", "pendingReview", "published", "offline", "archived");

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
            String categoryId,
            String merchantId,
            int page,
            int size
    ) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        String normalizedSaleStatus = normalizeOptionalSaleStatus(saleStatus);
        long total = mallAdminMapper.countProducts(
                trimToNull(keyword),
                normalizedPublishStatus,
                normalizedSaleStatus,
                trimToNull(categoryId),
                trimToNull(merchantId)
        );
        List<MallAdminRecords.ProductView> list = mallAdminMapper.findProductRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
                        normalizedSaleStatus,
                        trimToNull(categoryId),
                        trimToNull(merchantId),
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
                normalizeProductType(request.productType()),
                writeJson(defaultList(request.tags(), List.of()), List.of()),
                trimToNull(request.salesText()),
                value(request.minPrice()),
                Math.max(value(request.maxPrice()), value(request.minPrice())),
                request.marketMinPrice(),
                request.marketMaxPrice(),
                normalizeSaleStatus(defaultText(request.saleStatus(), "offSale")),
                parseApiTime(request.saleStartAt()),
                parseApiTime(request.saleEndAt()),
                requireText(request.mainImageUrl(), "mainImageUrl"),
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
                writeJson(normalizeShippingRule(request.shippingRule()), null),
                writeJson(audits, List.of()),
                writeJson(ticketProductCodes, List.of()),
                writeJson(defaultList(request.ticketBundleRules(), List.of()), List.of()),
                normalizePublishStatus(request.publishStatus()),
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
        String publishStatus = StringUtils.hasText(request.publishStatus())
                ? normalizePublishStatus(request.publishStatus())
                : row.publishStatus();
        String saleStatus = StringUtils.hasText(request.saleStatus())
                ? normalizeSaleStatus(request.saleStatus())
                : row.saleStatus();
        int affected = mallAdminMapper.updateProductStatus(row.spuId(), publishStatus, saleStatus, normalizeOperator(request.operator()), OffsetDateTime.now());
        if (affected <= 0) {
            throw new BizException("ADMIN_MALL_PRODUCT_NOT_FOUND", "商城商品不存在");
        }
        return findProduct(row.spuId());
    }

    public MallAdminRecords.PublishCheckResult checkProductPublish(String identity) {
        MallAdminRecords.ProductView product = toProductView(resolveProduct(identity));
        List<MallAdminRecords.PublishCheckItem> items = new ArrayList<>();
        addPublishCheck(
                items,
                "baseInfo",
                "基础信息",
                StringUtils.hasText(product.title()) && StringUtils.hasText(product.productCode()),
                "商品名称和编码不能为空",
                "basic"
        );
        addPublishCheck(
                items,
                "category",
                "商城分类",
                product.categoryIds() != null && !product.categoryIds().isEmpty(),
                "至少需要绑定一个商城分类",
                "category"
        );
        addPublishCheck(
                items,
                "images",
                "商品图片",
                StringUtils.hasText(product.mainImageUrl()),
                "主图不能为空",
                "media"
        );
        addPublishCheck(
                items,
                "sku",
                "SKU 配置",
                product.skus() != null && !product.skus().isEmpty(),
                "至少需要配置一个 SKU",
                "sku"
        );
        addPublishCheck(
                items,
                "stock",
                "可售库存",
                hasAvailableStock(product),
                "SKU 可售库存不足",
                "inventory"
        );
        addPublishCheck(
                items,
                "delivery",
                "配送配置",
                hasDeliveryConfig(product),
                "快递或自提配送配置不完整",
                "delivery"
        );
        addPublishCheck(
                items,
                "ticketLink",
                "票务关联",
                hasValidTicketLink(product),
                "票务联动商品必须绑定票务商品",
                "ticket"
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
                        new MallAdminRecords.DeliveryOption("standardExpress", "标准快递模板", false),
                        new MallAdminRecords.DeliveryOption("freeShipping", "包邮模板", false),
                        new MallAdminRecords.DeliveryOption("selfPickupOnly", "仅自提模板", false)
                ),
                List.of(
                        new MallAdminRecords.DeliveryOption("parkStore", "园区门店", false),
                        new MallAdminRecords.DeliveryOption("hotelConcierge", "酒店礼宾部", false),
                        new MallAdminRecords.DeliveryOption("pickupPoint", "园区自提点", false)
                )
        );
    }

    public PageResult<MallAdminRecords.RuleConflictRecord> ruleConflicts(String keyword, int page, int size) {
        String normalizedKeyword = trimToNull(keyword);
        List<MallAdminRecords.RuleConflictRecord> conflicts = new ArrayList<>();
        List<RecommendationRow> recommendations = mallAdminMapper.findRecommendationRows(null, null, 500, 0);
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
        List<GiftRuleRow> gifts = mallAdminMapper.findGiftRuleRows(null, null, 500, 0);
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

    public MallAdminRecords.CategoryView upsertCategory(MallAdminRecords.CategoryUpsertRequest request) {
        String categoryId = firstText(request.categoryId(), nextBusinessCode("MALL_CAT"));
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

    public PageResult<MallAdminRecords.RecommendationView> findRecommendations(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = mallAdminMapper.countRecommendations(trimToNull(keyword), normalizedPublishStatus);
        List<MallAdminRecords.RecommendationView> list = mallAdminMapper.findRecommendationRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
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

    public PageResult<MallAdminRecords.GiftRuleView> findGiftRules(String keyword, String publishStatus, int page, int size) {
        PageWindow window = pageWindow(page, size);
        String normalizedPublishStatus = normalizeOptionalPublishStatus(publishStatus);
        long total = mallAdminMapper.countGiftRules(trimToNull(keyword), normalizedPublishStatus);
        List<MallAdminRecords.GiftRuleView> list = mallAdminMapper.findGiftRuleRows(
                        trimToNull(keyword),
                        normalizedPublishStatus,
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
            String targetPath
    ) {
        items.add(new MallAdminRecords.PublishCheckItem(
                key,
                name,
                passed,
                passed ? null : reason,
                targetPath
        ));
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
        if ("pickup".equals(mode)) {
            return StringUtils.hasText(rule.pickupStoreId());
        }
        return SHIPPING_MODES.contains(mode);
    }

    private boolean hasValidTicketLink(MallAdminRecords.ProductView product) {
        String productType = defaultText(product.productType(), "normal");
        if (!productType.toLowerCase().contains("ticket")) {
            return true;
        }
        return product.ticketProductCodes() != null && !product.ticketProductCodes().isEmpty();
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
        return new MallAdminRecords.ProductView(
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
                readList(row.tags(), STRING_LIST_TYPE, List.of()),
                row.salesText(),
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
        );
    }

    private MallAdminRecords.CategoryView toCategoryView(CategoryRow row) {
        return new MallAdminRecords.CategoryView(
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
        );
    }

    private MallAdminRecords.RecommendationView toRecommendationView(RecommendationRow row) {
        return new MallAdminRecords.RecommendationView(
                row.poolId(),
                row.title(),
                row.placement(),
                row.keyword(),
                row.sourceType(),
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
        );
    }

    private MallAdminRecords.GiftRuleView toGiftRuleView(GiftRuleRow row) {
        return new MallAdminRecords.GiftRuleView(
                row.giftRuleId(),
                row.title(),
                row.conditionType(),
                row.thresholdAmount(),
                row.thresholdQuantity(),
                readList(row.applicableProductIds(), STRING_LIST_TYPE, List.of()),
                readList(row.giftProductIds(), STRING_LIST_TYPE, List.of()),
                row.giftQuantity(),
                row.stockLimit(),
                formatTime(row.startAt()),
                formatTime(row.endAt()),
                row.publishStatus(),
                readList(row.channels(), STRING_LIST_TYPE, List.of("miniProgram")),
                formatTime(row.effectiveAt()),
                formatTime(row.expiredAt()),
                row.operator(),
                formatTime(row.updatedAt())
        );
    }

    private MallAdminRecords.InventoryRecordView toInventoryView(InventoryRow row) {
        return new MallAdminRecords.InventoryRecordView(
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
        );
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

    private MallAdminRecords.ShippingRule normalizeShippingRule(MallAdminRecords.ShippingRule shippingRule) {
        MallAdminRecords.ShippingRule fallback = defaultShippingRule();
        if (shippingRule == null) {
            return fallback;
        }
        return new MallAdminRecords.ShippingRule(
                normalizeShippingMode(defaultText(shippingRule.shippingMode(), fallback.shippingMode())),
                shippingRule.freightAmount(),
                shippingRule.freeShippingThreshold(),
                defaultList(shippingRule.supportedRegionKeywords(), List.of()),
                defaultList(shippingRule.unsupportedRegionKeywords(), List.of()),
                trimToNull(shippingRule.pickupStoreId()),
                trimToNull(shippingRule.reasonText())
        );
    }

    private MallAdminRecords.ShippingRule defaultShippingRule() {
        return new MallAdminRecords.ShippingRule("express", 0, null, List.of(), List.of(), null, null);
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
        String normalized = defaultText(value, "normal");
        if (!PRODUCT_TYPES.contains(normalized)) {
            throw new BizException("ADMIN_MALL_PRODUCT_TYPE_INVALID", "productType 不合法");
        }
        return normalized;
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
