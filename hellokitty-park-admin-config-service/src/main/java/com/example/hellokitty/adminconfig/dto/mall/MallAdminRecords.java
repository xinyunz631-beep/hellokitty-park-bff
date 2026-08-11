package com.example.hellokitty.adminconfig.dto.mall;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

/**
 * 管理后台商城中心接口 DTO。
 */
public final class MallAdminRecords {

    private MallAdminRecords() {
    }

    public record ImageAsset(
            String id,
            String url,
            String alt,
            int sortOrder
    ) {
    }

    public record SkuSpecOption(
            String optionId,
            String label,
            boolean disabled,
            String disabledReason,
            String imageUrl
    ) {
    }

    public record SkuSpecGroup(
            String groupId,
            String title,
            int sortOrder,
            List<SkuSpecOption> options
    ) {
    }

    public record Sku(
            String skuId,
            String skuCode,
            Map<String, String> optionIds,
            String skuText,
            String imageUrl,
            long price,
            Long marketPrice,
            Long costPrice,
            int stock,
            int totalStock,
            int soldStock,
            int lockedStock,
            int safetyStock,
            String barcode,
            Integer weight,
            String volumeText,
            String giftText,
            Integer limitPerOrder,
            String preSaleShipAt,
            String warehouseId,
            String channel,
            String saleStatus
    ) {
    }

    public record ShippingRule(
            String shippingMode,
            long freightAmount,
            Long freeShippingThreshold,
            String deliveryTemplateId,
            List<String> supportedRegionKeywords,
            List<String> unsupportedRegionKeywords,
            String pickupStoreId,
            List<String> pickupPointIds,
            String reasonText
    ) {
    }

    public record AuditRecord(
            String id,
            String action,
            String operator,
            String operatedAt,
            String remark
    ) {
    }

    public record TicketBundleRule(
            String ruleId,
            String ruleType,
            String ticketProductCode,
            int quantity,
            boolean required,
            String displayText
    ) {
    }

    public record ProductView(
            String spuId,
            String productCode,
            String title,
            String subtitle,
            List<String> categoryIds,
            String brandName,
            String characterName,
            String merchantId,
            String merchantName,
            String productType,
            String businessScope,
            String linkedBizId,
            String linkedBizTitle,
            String linkedBizRuleText,
            List<String> memberLevelCodes,
            Long pointsPrice,
            String shelfStatus,
            List<String> healthFlags,
            List<String> fulfillmentMethods,
            List<String> tags,
            String salesText,
            int salesCount,
            long minPrice,
            long maxPrice,
            Long marketMinPrice,
            Long marketMaxPrice,
            String saleStatus,
            String saleStartAt,
            String saleEndAt,
            String mainImageUrl,
            List<ImageAsset> galleryImages,
            List<ImageAsset> detailImages,
            String detailHtml,
            String shareTitle,
            String shareImageUrl,
            String servicePhone,
            Map<String, String> paramGroups,
            int limitPerOrder,
            Integer limitPerMember,
            boolean canRefund,
            boolean canAfterSale,
            String afterSaleRule,
            List<String> couponIds,
            String promotionText,
            List<String> recommendProductIds,
            List<SkuSpecGroup> specGroups,
            List<Sku> skus,
            ShippingRule shippingRule,
            List<AuditRecord> auditRecords,
            List<String> ticketProductCodes,
            List<TicketBundleRule> ticketBundleRules,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record ProductUpsertRequest(
            @NotBlank(message = "productCode 不能为空，请填写真实商品编码")
            String productCode,
            String spuId,
            @NotBlank(message = "title 不能为空")
            String title,
            String subtitle,
            List<String> categoryIds,
            String brandName,
            String characterName,
            @NotBlank(message = "merchantId 不能为空")
            String merchantId,
            @NotBlank(message = "merchantName 不能为空")
            String merchantName,
            @NotBlank(message = "productType 不能为空")
            String productType,
            String businessScope,
            String linkedBizId,
            String linkedBizTitle,
            String linkedBizRuleText,
            List<String> memberLevelCodes,
            Long pointsPrice,
            String shelfStatus,
            List<String> healthFlags,
            List<String> fulfillmentMethods,
            List<String> tags,
            String salesText,
            Long minPrice,
            Long maxPrice,
            Long marketMinPrice,
            Long marketMaxPrice,
            String saleStatus,
            String saleStartAt,
            String saleEndAt,
            String mainImageUrl,
            List<ImageAsset> galleryImages,
            List<ImageAsset> detailImages,
            String detailHtml,
            String shareTitle,
            String shareImageUrl,
            String servicePhone,
            Map<String, String> paramGroups,
            Integer limitPerOrder,
            Integer limitPerMember,
            Boolean canRefund,
            Boolean canAfterSale,
            String afterSaleRule,
            List<String> couponIds,
            String promotionText,
            List<String> recommendProductIds,
            List<SkuSpecGroup> specGroups,
            List<Sku> skus,
            ShippingRule shippingRule,
            List<String> ticketProductCodes,
            List<TicketBundleRule> ticketBundleRules,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record OperationRequest(
            String operation,
            String operationType,
            String action,
            String reason,
            String reasonText,
            String remark,
            String operator
    ) {
    }

    public record ProductStatusUpdateRequest(
            String publishStatus,
            String saleStatus,
            String reasonText,
            String operator
    ) {
    }

    public record PublishCheckItem(
            String checkKey,
            String checkName,
            boolean passed,
            String reason,
            String targetPath,
            String severity,
            String actionHint
    ) {
    }

    public record PublishCheckResult(
            boolean passed,
            List<PublishCheckItem> items
    ) {
    }

    public record DeliveryOption(
            String value,
            String label,
            Boolean disabled,
            String providerCode,
            String providerName,
            String billingRuleText,
            String regionRuleText,
            Boolean enabled
    ) {
    }

    public record DeliveryOptions(
            List<DeliveryOption> templates,
            List<DeliveryOption> pickupPoints
    ) {
    }

    public record RuleConflictRecord(
            String conflictId,
            String ruleTitle,
            String conflictReason
    ) {
    }

    public record RuleConflictQuery(
            String scene,
            String excludeId,
            String keyword,
            String placement,
            String sourceType,
            List<String> linkedProductIds,
            String conditionType,
            List<String> applicableProductIds,
            List<String> giftProductIds,
            String publishStatus,
            String startAt,
            String endAt
    ) {
    }

    public record CategoryView(
            String categoryId,
            String parentId,
            String title,
            String iconUrl,
            String bannerUrl,
            int sortOrder,
            int linkedProductCount,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record CategoryUpsertRequest(
            String categoryId,
            String parentId,
            @NotBlank(message = "title 不能为空")
            String title,
            String iconUrl,
            String bannerUrl,
            Integer sortOrder,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record RecommendationView(
            String poolId,
            String title,
            String placement,
            String keyword,
            String sourceType,
            String sourceRefType,
            String sourceRefId,
            List<String> sourceRefIds,
            String sourceRefLabel,
            List<String> linkedProductIds,
            int sortOrder,
            String startAt,
            String endAt,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record RecommendationUpsertRequest(
            String poolId,
            @NotBlank(message = "title 不能为空")
            String title,
            @NotBlank(message = "placement 不能为空")
            String placement,
            String keyword,
            @NotBlank(message = "sourceType 不能为空")
            String sourceType,
            String sourceRefType,
            String sourceRefId,
            List<String> sourceRefIds,
            String sourceRefLabel,
            List<String> linkedProductIds,
            Integer sortOrder,
            String startAt,
            String endAt,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record GiftRuleView(
            String giftRuleId,
            String title,
            String conditionType,
            Long thresholdAmount,
            Integer thresholdQuantity,
            List<String> applicableProductIds,
            List<String> giftProductIds,
            List<String> couponTemplateIds,
            int giftQuantity,
            int stockLimit,
            int issuedCount,
            int lockedCount,
            int remainingCount,
            String unavailableReason,
            String startAt,
            String endAt,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
    }

    public record GiftRuleUpsertRequest(
            String giftRuleId,
            @NotBlank(message = "title 不能为空")
            String title,
            @NotBlank(message = "conditionType 不能为空")
            String conditionType,
            Long thresholdAmount,
            Integer thresholdQuantity,
            List<String> applicableProductIds,
            List<String> giftProductIds,
            List<String> couponTemplateIds,
            Integer giftQuantity,
            Integer stockLimit,
            String startAt,
            String endAt,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator
    ) {
    }

    public record InventoryRecordView(
            String inventoryId,
            String spuId,
            String skuId,
            String productTitle,
            String skuText,
            String warehouseId,
            String warehouseName,
            String channel,
            long price,
            int stock,
            int totalStock,
            int soldStock,
            int lockedStock,
            int safetyStock,
            String saleStatus,
            String shippingMode,
            long freightAmount,
            Long freeShippingThreshold,
            String pickupStoreId,
            List<String> supportedRegionKeywords,
            List<String> unsupportedRegionKeywords,
            String reasonText,
            String operator,
            String updatedAt
    ) {
    }

    public record InventoryUpdateRequest(
            String warehouseId,
            String channel,
            Long price,
            Integer stock,
            Integer totalStock,
            Integer safetyStock,
            String saleStatus,
            String shippingMode,
            Long freightAmount,
            Long freeShippingThreshold,
            String pickupStoreId,
            List<String> supportedRegionKeywords,
            List<String> unsupportedRegionKeywords,
            String reasonText,
            String operator
    ) {
    }

    public record TicketProductOption(
            String productCode,
            String title,
            String productType,
            String publishStatus,
            long minPrice,
            long maxPrice,
            List<String> channels,
            String updatedAt
    ) {
    }
}
