package com.example.hellokitty.order.runtime.mall;

import com.example.hellokitty.order.runtime.mall.MallRuntimeRecords;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 商城运行时脏值净化工具。
 */
public final class MallRuntimeSanitizer {

    private static final List<String> TEXT_PLACEHOLDERS = List.of("UAT商城联调商品");

    private static final Set<String> EXACT_TEXT_PLACEHOLDERS = Set.of("默认规格");

    private static final Pattern URL_PLACEHOLDER_PATTERN = Pattern.compile("/mock-\\d{8}(?:[/?#]|$)", Pattern.CASE_INSENSITIVE);

    private static final Pattern HTML_URL_PLACEHOLDER_PATTERN = Pattern.compile(
            "https?://[^\\s\"'<>]*/mock-\\d{8}[^\\s\"'<>]*",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern EDGE_PUNCTUATION_PATTERN = Pattern.compile("^[\\s:：,，;；|/、-]+|[\\s:：,，;；|/、-]+$");

    private static final Pattern EMPTY_HTML_BLOCK_PATTERN = Pattern.compile(
            "<(p|div|span)>\\s*(?:&nbsp;|\\s|<br\\s*/?>)*</\\1>",
            Pattern.CASE_INSENSITIVE
    );

    private MallRuntimeSanitizer() {
    }

    /**
     * 清洗商城文本中的联调占位词。
     */
    public static String sanitizeText(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        if (EXACT_TEXT_PLACEHOLDERS.contains(normalized)) {
            return "";
        }
        String sanitized = normalized;
        for (String placeholder : TEXT_PLACEHOLDERS) {
            sanitized = sanitized.replace(placeholder, "");
        }
        String compacted = compactText(sanitized);
        return EXACT_TEXT_PLACEHOLDERS.contains(compacted) ? "" : compacted;
    }

    /**
     * 清洗商城图片 URL 中的联调 mock 地址。
     */
    public static String sanitizeUrl(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        return URL_PLACEHOLDER_PATTERN.matcher(normalized).find() ? "" : normalized;
    }

    /**
     * 清洗商城富文本中的联调文案和 mock 图片地址。
     */
    public static String sanitizeHtml(String value) {
        String normalized = trimText(value);
        if (!StringUtils.hasText(normalized)) {
            return "";
        }
        String sanitized = normalized;
        for (String placeholder : TEXT_PLACEHOLDERS) {
            sanitized = sanitized.replace(placeholder, "");
        }
        sanitized = HTML_URL_PLACEHOLDER_PATTERN.matcher(sanitized).replaceAll("");
        sanitized = sanitized.replaceAll("(^|>)(\\s*[：:，,、;；|/.-]+)", "$1");
        sanitized = EMPTY_HTML_BLOCK_PATTERN.matcher(sanitized).replaceAll("");
        String plainText = compactText(
                sanitized
                        .replaceAll("<[^>]+>", " ")
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
        );
        return StringUtils.hasText(plainText) ? sanitized.trim() : "";
    }

    /**
     * 清洗字符串列表。
     */
    public static List<String> sanitizeTextList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> sanitized = new ArrayList<>();
        for (String value : values) {
            String cleaned = sanitizeText(value);
            if (StringUtils.hasText(cleaned)) {
                sanitized.add(cleaned);
            }
        }
        return List.copyOf(sanitized);
    }

    /**
     * 按字段名递归清洗通用 Map 响应。
     */
    public static Map<String, Object> sanitizeObjectMap(Map<String, ?> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        LinkedHashMap<String, Object> sanitized = new LinkedHashMap<>();
        source.forEach((key, value) -> sanitized.put(String.valueOf(key), sanitizeObjectValue(String.valueOf(key), value)));
        return sanitized;
    }

    /**
     * 清洗商品详情视图。
     */
    public static MallRuntimeRecords.ProductView sanitizeProductView(MallRuntimeRecords.ProductView view) {
        if (view == null) {
            return null;
        }
        return new MallRuntimeRecords.ProductView(
                view.spuId(),
                view.productCode(),
                sanitizeText(view.title()),
                sanitizeText(view.subtitle()),
                view.categoryIds(),
                sanitizeText(view.brandName()),
                sanitizeText(view.characterName()),
                view.merchantId(),
                sanitizeText(view.merchantName()),
                view.productType(),
                view.businessScope(),
                view.linkedBizId(),
                sanitizeText(view.linkedBizTitle()),
                sanitizeText(view.linkedBizRuleText()),
                view.memberLevelCodes(),
                view.pointsPrice(),
                view.shelfStatus(),
                view.healthFlags(),
                view.fulfillmentMethods(),
                sanitizeTextList(view.tags()),
                sanitizeText(view.salesText()),
                Math.max(view.salesCount(), 0),
                view.minPrice(),
                view.maxPrice(),
                view.marketMinPrice(),
                view.marketMaxPrice(),
                view.saleStatus(),
                view.saleStartAt(),
                view.saleEndAt(),
                sanitizeUrl(view.mainImageUrl()),
                sanitizeImageAssets(view.galleryImages()),
                sanitizeImageAssets(view.detailImages()),
                sanitizeHtml(view.detailHtml()),
                sanitizeText(view.shareTitle()),
                sanitizeUrl(view.shareImageUrl()),
                sanitizeText(view.servicePhone()),
                sanitizeStringMap(view.paramGroups(), true),
                view.limitPerOrder(),
                view.limitPerMember(),
                view.canRefund(),
                view.canAfterSale(),
                sanitizeText(view.afterSaleRule()),
                view.couponIds(),
                sanitizeText(view.promotionText()),
                view.recommendProductIds(),
                sanitizeSpecGroups(view.specGroups()),
                sanitizeSkus(view.skus()),
                sanitizeShippingRule(view.shippingRule()),
                sanitizeAuditRecords(view.auditRecords()),
                view.ticketProductCodes(),
                sanitizeTicketBundleRules(view.ticketBundleRules()),
                view.publishStatus(),
                view.channels(),
                view.effectiveAt(),
                view.expiredAt(),
                view.operator(),
                view.updatedAt()
        );
    }

    /**
     * 清洗分类视图。
     */
    public static MallRuntimeRecords.CategoryView sanitizeCategoryView(MallRuntimeRecords.CategoryView view) {
        if (view == null) {
            return null;
        }
        return new MallRuntimeRecords.CategoryView(
                view.categoryId(),
                view.parentId(),
                firstText(sanitizeText(view.title()), view.categoryId()),
                sanitizeUrl(view.iconUrl()),
                sanitizeUrl(view.bannerUrl()),
                view.sortOrder(),
                view.linkedProductCount(),
                view.publishStatus(),
                view.channels(),
                view.effectiveAt(),
                view.expiredAt(),
                view.operator(),
                view.updatedAt()
        );
    }

    /**
     * 清洗推荐位视图。
     */
    public static MallRuntimeRecords.RecommendationView sanitizeRecommendationView(MallRuntimeRecords.RecommendationView view) {
        if (view == null) {
            return null;
        }
        return new MallRuntimeRecords.RecommendationView(
                view.poolId(),
                firstText(sanitizeText(view.title()), view.poolId()),
                view.placement(),
                sanitizeText(view.keyword()),
                view.sourceType(),
                view.sourceRefType(),
                view.sourceRefId(),
                view.sourceRefIds(),
                sanitizeText(view.sourceRefLabel()),
                view.linkedProductIds(),
                view.sortOrder(),
                view.startAt(),
                view.endAt(),
                view.publishStatus(),
                view.channels(),
                view.effectiveAt(),
                view.expiredAt(),
                view.operator(),
                view.updatedAt()
        );
    }

    /**
     * 清洗赠品规则视图。
     */
    public static MallRuntimeRecords.GiftRuleView sanitizeGiftRuleView(MallRuntimeRecords.GiftRuleView view) {
        if (view == null) {
            return null;
        }
        return new MallRuntimeRecords.GiftRuleView(
                view.giftRuleId(),
                firstText(sanitizeText(view.title()), view.giftRuleId()),
                view.conditionType(),
                view.thresholdAmount(),
                view.thresholdQuantity(),
                view.applicableProductIds(),
                view.giftProductIds(),
                view.couponTemplateIds(),
                view.giftQuantity(),
                view.stockLimit(),
                view.issuedCount(),
                view.lockedCount(),
                view.remainingCount(),
                sanitizeText(view.unavailableReason()),
                view.startAt(),
                view.endAt(),
                view.publishStatus(),
                view.channels(),
                view.effectiveAt(),
                view.expiredAt(),
                view.operator(),
                view.updatedAt()
        );
    }

    /**
     * 清洗库存视图。
     */
    public static MallRuntimeRecords.InventoryRecordView sanitizeInventoryRecordView(MallRuntimeRecords.InventoryRecordView view) {
        if (view == null) {
            return null;
        }
        return new MallRuntimeRecords.InventoryRecordView(
                view.inventoryId(),
                view.spuId(),
                view.skuId(),
                sanitizeText(view.productTitle()),
                sanitizeText(view.skuText()),
                view.warehouseId(),
                view.warehouseName(),
                view.channel(),
                view.price(),
                view.stock(),
                view.totalStock(),
                view.soldStock(),
                view.lockedStock(),
                view.safetyStock(),
                view.saleStatus(),
                view.shippingMode(),
                view.freightAmount(),
                view.freeShippingThreshold(),
                view.pickupStoreId(),
                sanitizeTextList(view.supportedRegionKeywords()),
                sanitizeTextList(view.unsupportedRegionKeywords()),
                sanitizeText(view.reasonText()),
                view.operator(),
                view.updatedAt()
        );
    }

    private static List<MallRuntimeRecords.ImageAsset> sanitizeImageAssets(List<MallRuntimeRecords.ImageAsset> assets) {
        if (assets == null || assets.isEmpty()) {
            return List.of();
        }
        List<MallRuntimeRecords.ImageAsset> sanitized = new ArrayList<>();
        for (MallRuntimeRecords.ImageAsset asset : assets) {
            if (asset == null) {
                continue;
            }
            String url = sanitizeUrl(asset.url());
            if (!StringUtils.hasText(url)) {
                continue;
            }
            sanitized.add(new MallRuntimeRecords.ImageAsset(
                    asset.id(),
                    url,
                    sanitizeText(asset.alt()),
                    asset.sortOrder()
            ));
        }
        return List.copyOf(sanitized);
    }

    private static List<MallRuntimeRecords.SkuSpecGroup> sanitizeSpecGroups(List<MallRuntimeRecords.SkuSpecGroup> groups) {
        if (groups == null || groups.isEmpty()) {
            return List.of();
        }
        List<MallRuntimeRecords.SkuSpecGroup> sanitized = new ArrayList<>();
        for (MallRuntimeRecords.SkuSpecGroup group : groups) {
            if (group == null) {
                continue;
            }
            List<MallRuntimeRecords.SkuSpecOption> options = new ArrayList<>();
            if (group.options() != null) {
                for (MallRuntimeRecords.SkuSpecOption option : group.options()) {
                    if (option == null) {
                        continue;
                    }
                    options.add(new MallRuntimeRecords.SkuSpecOption(
                            option.optionId(),
                            firstText(sanitizeText(option.label()), option.optionId()),
                            option.disabled(),
                            sanitizeText(option.disabledReason()),
                            sanitizeUrl(option.imageUrl())
                    ));
                }
            }
            sanitized.add(new MallRuntimeRecords.SkuSpecGroup(
                    group.groupId(),
                    firstText(sanitizeText(group.title()), group.groupId()),
                    group.sortOrder(),
                    List.copyOf(options)
            ));
        }
        return List.copyOf(sanitized);
    }

    private static List<MallRuntimeRecords.Sku> sanitizeSkus(List<MallRuntimeRecords.Sku> skus) {
        if (skus == null || skus.isEmpty()) {
            return List.of();
        }
        List<MallRuntimeRecords.Sku> sanitized = new ArrayList<>();
        for (MallRuntimeRecords.Sku sku : skus) {
            if (sku == null) {
                continue;
            }
            sanitized.add(new MallRuntimeRecords.Sku(
                    sku.skuId(),
                    sku.skuCode(),
                    sku.optionIds(),
                    sanitizeText(sku.skuText()),
                    sanitizeUrl(sku.imageUrl()),
                    sku.price(),
                    sku.marketPrice(),
                    sku.costPrice(),
                    sku.stock(),
                    sku.totalStock(),
                    sku.soldStock(),
                    sku.lockedStock(),
                    sku.safetyStock(),
                    sku.barcode(),
                    sku.weight(),
                    sanitizeText(sku.volumeText()),
                    sanitizeText(sku.giftText()),
                    sku.limitPerOrder(),
                    sku.preSaleShipAt(),
                    sku.warehouseId(),
                    sku.channel(),
                    sku.saleStatus()
            ));
        }
        return List.copyOf(sanitized);
    }

    private static MallRuntimeRecords.ShippingRule sanitizeShippingRule(MallRuntimeRecords.ShippingRule rule) {
        if (rule == null) {
            return null;
        }
        return new MallRuntimeRecords.ShippingRule(
                rule.shippingMode(),
                rule.freightAmount(),
                rule.freeShippingThreshold(),
                rule.deliveryTemplateId(),
                sanitizeTextList(rule.supportedRegionKeywords()),
                sanitizeTextList(rule.unsupportedRegionKeywords()),
                rule.pickupStoreId(),
                rule.pickupPointIds() == null ? List.of() : List.copyOf(rule.pickupPointIds()),
                sanitizeText(rule.reasonText())
        );
    }

    private static List<MallRuntimeRecords.AuditRecord> sanitizeAuditRecords(List<MallRuntimeRecords.AuditRecord> records) {
        if (records == null || records.isEmpty()) {
            return List.of();
        }
        List<MallRuntimeRecords.AuditRecord> sanitized = new ArrayList<>();
        for (MallRuntimeRecords.AuditRecord record : records) {
            if (record == null) {
                continue;
            }
            sanitized.add(new MallRuntimeRecords.AuditRecord(
                    record.id(),
                    record.action(),
                    record.operator(),
                    record.operatedAt(),
                    sanitizeText(record.remark())
            ));
        }
        return List.copyOf(sanitized);
    }

    private static List<MallRuntimeRecords.TicketBundleRule> sanitizeTicketBundleRules(List<MallRuntimeRecords.TicketBundleRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        List<MallRuntimeRecords.TicketBundleRule> sanitized = new ArrayList<>();
        for (MallRuntimeRecords.TicketBundleRule rule : rules) {
            if (rule == null) {
                continue;
            }
            sanitized.add(new MallRuntimeRecords.TicketBundleRule(
                    rule.ruleId(),
                    rule.ruleType(),
                    rule.ticketProductCode(),
                    rule.quantity(),
                    rule.required(),
                    sanitizeText(rule.displayText())
            ));
        }
        return List.copyOf(sanitized);
    }

    private static Map<String, String> sanitizeStringMap(Map<String, String> values, boolean dropBlankValue) {
        if (values == null || values.isEmpty()) {
            return Map.of();
        }
        LinkedHashMap<String, String> sanitized = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (!StringUtils.hasText(key)) {
                return;
            }
            String cleaned = sanitizeText(value);
            if (dropBlankValue && !StringUtils.hasText(cleaned)) {
                return;
            }
            sanitized.put(key, cleaned);
        });
        return sanitized;
    }

    private static Object sanitizeObjectValue(String key, Object value) {
        if (value instanceof Map<?, ?> map) {
            return sanitizeObjectMap(stringKeyMap(map));
        }
        if (value instanceof List<?> list) {
            return sanitizeObjectList(key, list);
        }
        if (value instanceof String text) {
            return sanitizeStringByKey(key, text);
        }
        return value;
    }

    private static List<Object> sanitizeObjectList(String key, List<?> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Object> sanitized = new ArrayList<>();
        for (Object item : list) {
            Object cleaned = sanitizeObjectValue(key, item);
            if (cleaned instanceof String text && !StringUtils.hasText(text)) {
                continue;
            }
            sanitized.add(cleaned);
        }
        return List.copyOf(sanitized);
    }

    private static Map<String, Object> stringKeyMap(Map<?, ?> source) {
        LinkedHashMap<String, Object> normalized = new LinkedHashMap<>();
        source.forEach((key, value) -> normalized.put(String.valueOf(key), value));
        return normalized;
    }

    private static String sanitizeStringByKey(String key, String value) {
        String normalizedKey = trimText(key).toLowerCase();
        if (normalizedKey.contains("html")) {
            return sanitizeHtml(value);
        }
        if (normalizedKey.contains("url") || "src".equals(normalizedKey)) {
            return sanitizeUrl(value);
        }
        return sanitizeText(value);
    }

    private static String compactText(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return EDGE_PUNCTUATION_PATTERN.matcher(value.replaceAll("\\s+", " ").trim()).replaceAll("").trim();
    }

    private static String trimText(String value) {
        return value == null ? "" : value.trim();
    }

    private static String firstText(String... values) {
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
}
