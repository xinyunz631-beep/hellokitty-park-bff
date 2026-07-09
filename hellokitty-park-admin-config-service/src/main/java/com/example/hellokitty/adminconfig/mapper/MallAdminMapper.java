package com.example.hellokitty.adminconfig.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 管理后台商城配置 Mapper。
 */
@Mapper
public interface MallAdminMapper {

    long countProducts(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("productType") String productType,
            @Param("businessScope") String businessScope,
            @Param("shelfStatus") String shelfStatus,
            @Param("healthFlag") String healthFlag,
            @Param("categoryId") String categoryId,
            @Param("merchantId") String merchantId,
            @Param("channel") String channel,
            @Param("updatedStartAt") OffsetDateTime updatedStartAt,
            @Param("updatedEndExclusive") OffsetDateTime updatedEndExclusive
    );

    List<ProductRow> findProductRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("productType") String productType,
            @Param("businessScope") String businessScope,
            @Param("shelfStatus") String shelfStatus,
            @Param("healthFlag") String healthFlag,
            @Param("categoryId") String categoryId,
            @Param("merchantId") String merchantId,
            @Param("channel") String channel,
            @Param("updatedStartAt") OffsetDateTime updatedStartAt,
            @Param("updatedEndExclusive") OffsetDateTime updatedEndExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    ProductRow findProductRowByIdentity(@Param("identity") String identity);

    int upsertProduct(
            @Param("spuId") String spuId,
            @Param("productCode") String productCode,
            @Param("title") String title,
            @Param("subtitle") String subtitle,
            @Param("categoryIds") String categoryIds,
            @Param("brandName") String brandName,
            @Param("characterName") String characterName,
            @Param("merchantId") String merchantId,
            @Param("merchantName") String merchantName,
            @Param("productType") String productType,
            @Param("businessScope") String businessScope,
            @Param("linkedBizId") String linkedBizId,
            @Param("linkedBizTitle") String linkedBizTitle,
            @Param("linkedBizRuleText") String linkedBizRuleText,
            @Param("memberLevelCodes") String memberLevelCodes,
            @Param("pointsPrice") Long pointsPrice,
            @Param("shelfStatus") String shelfStatus,
            @Param("healthFlags") String healthFlags,
            @Param("fulfillmentMethods") String fulfillmentMethods,
            @Param("tags") String tags,
            @Param("salesText") String salesText,
            @Param("minPrice") long minPrice,
            @Param("maxPrice") long maxPrice,
            @Param("marketMinPrice") Long marketMinPrice,
            @Param("marketMaxPrice") Long marketMaxPrice,
            @Param("saleStatus") String saleStatus,
            @Param("saleStartAt") OffsetDateTime saleStartAt,
            @Param("saleEndAt") OffsetDateTime saleEndAt,
            @Param("mainImageUrl") String mainImageUrl,
            @Param("galleryImages") String galleryImages,
            @Param("detailImages") String detailImages,
            @Param("detailHtml") String detailHtml,
            @Param("shareTitle") String shareTitle,
            @Param("shareImageUrl") String shareImageUrl,
            @Param("servicePhone") String servicePhone,
            @Param("paramGroups") String paramGroups,
            @Param("limitPerOrder") int limitPerOrder,
            @Param("limitPerMember") Integer limitPerMember,
            @Param("canRefund") boolean canRefund,
            @Param("canAfterSale") boolean canAfterSale,
            @Param("afterSaleRule") String afterSaleRule,
            @Param("couponIds") String couponIds,
            @Param("promotionText") String promotionText,
            @Param("recommendProductIds") String recommendProductIds,
            @Param("specGroups") String specGroups,
            @Param("skus") String skus,
            @Param("shippingRule") String shippingRule,
            @Param("auditRecords") String auditRecords,
            @Param("ticketProductCodes") String ticketProductCodes,
            @Param("ticketBundleRules") String ticketBundleRules,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateProductDeleted(
            @Param("spuId") String spuId,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("auditRecords") String auditRecords,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateProductStatus(
            @Param("spuId") String spuId,
            @Param("publishStatus") String publishStatus,
            @Param("saleStatus") String saleStatus,
            @Param("auditRecords") String auditRecords,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateProductSkus(
            @Param("spuId") String spuId,
            @Param("skus") String skus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int deleteProductSkus(
            @Param("spuId") String spuId,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int upsertSku(
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("skuCode") String skuCode,
            @Param("optionIds") String optionIds,
            @Param("skuText") String skuText,
            @Param("imageUrl") String imageUrl,
            @Param("price") long price,
            @Param("marketPrice") Long marketPrice,
            @Param("costPrice") Long costPrice,
            @Param("stock") int stock,
            @Param("totalStock") int totalStock,
            @Param("soldStock") int soldStock,
            @Param("lockedStock") int lockedStock,
            @Param("safetyStock") int safetyStock,
            @Param("barcode") String barcode,
            @Param("weight") Integer weight,
            @Param("volumeText") String volumeText,
            @Param("giftText") String giftText,
            @Param("limitPerOrder") Integer limitPerOrder,
            @Param("preSaleShipAt") OffsetDateTime preSaleShipAt,
            @Param("warehouseId") String warehouseId,
            @Param("channel") String channel,
            @Param("saleStatus") String saleStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    List<SkuRow> findSkuRows(@Param("spuId") String spuId);

    SkuRow findSkuRowByInventoryId(@Param("inventoryId") String inventoryId);

    int upsertInventory(
            @Param("inventoryId") String inventoryId,
            @Param("spuId") String spuId,
            @Param("skuId") String skuId,
            @Param("warehouseId") String warehouseId,
            @Param("channel") String channel,
            @Param("price") long price,
            @Param("stock") int stock,
            @Param("totalStock") int totalStock,
            @Param("soldStock") int soldStock,
            @Param("lockedStock") int lockedStock,
            @Param("safetyStock") int safetyStock,
            @Param("saleStatus") String saleStatus,
            @Param("shippingMode") String shippingMode,
            @Param("freightAmount") long freightAmount,
            @Param("freeShippingThreshold") Long freeShippingThreshold,
            @Param("pickupStoreId") String pickupStoreId,
            @Param("supportedRegionKeywords") String supportedRegionKeywords,
            @Param("unsupportedRegionKeywords") String unsupportedRegionKeywords,
            @Param("reasonText") String reasonText,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    InventoryRow findInventoryRowById(@Param("inventoryId") String inventoryId);

    List<InventoryRow> findInventoryRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    long countInventoryRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus
    );

    long countCategories(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus
    );

    List<CategoryRow> findCategoryRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    CategoryRow findCategoryRowByIdentity(@Param("identity") String identity);

    int upsertCategory(
            @Param("categoryId") String categoryId,
            @Param("parentId") String parentId,
            @Param("title") String title,
            @Param("iconUrl") String iconUrl,
            @Param("bannerUrl") String bannerUrl,
            @Param("sortOrder") int sortOrder,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateCategoryStatus(
            @Param("categoryId") String categoryId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateCategoryDeleted(
            @Param("categoryId") String categoryId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countRecommendations(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("placement") String placement
    );

    List<RecommendationRow> findRecommendationRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("placement") String placement,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    RecommendationRow findRecommendationRowByIdentity(@Param("identity") String identity);

    int upsertRecommendation(
            @Param("poolId") String poolId,
            @Param("title") String title,
            @Param("placement") String placement,
            @Param("keyword") String keyword,
            @Param("sourceType") String sourceType,
            @Param("sourceRefType") String sourceRefType,
            @Param("sourceRefId") String sourceRefId,
            @Param("sourceRefIds") String sourceRefIds,
            @Param("sourceRefLabel") String sourceRefLabel,
            @Param("linkedProductIds") String linkedProductIds,
            @Param("sortOrder") int sortOrder,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    long countGiftRules(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("conditionType") String conditionType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive
    );

    List<GiftRuleRow> findGiftRuleRows(
            @Param("keyword") String keyword,
            @Param("publishStatus") String publishStatus,
            @Param("conditionType") String conditionType,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endExclusive") OffsetDateTime endExclusive,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    GiftRuleRow findGiftRuleRowByIdentity(@Param("identity") String identity);

    int upsertGiftRule(
            @Param("giftRuleId") String giftRuleId,
            @Param("title") String title,
            @Param("conditionType") String conditionType,
            @Param("thresholdAmount") Long thresholdAmount,
            @Param("thresholdQuantity") Integer thresholdQuantity,
            @Param("applicableProductIds") String applicableProductIds,
            @Param("giftProductIds") String giftProductIds,
            @Param("couponTemplateIds") String couponTemplateIds,
            @Param("giftQuantity") int giftQuantity,
            @Param("stockLimit") int stockLimit,
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt,
            @Param("publishStatus") String publishStatus,
            @Param("channels") String channels,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("expiredAt") OffsetDateTime expiredAt,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int updateGiftRuleStatus(
            @Param("giftRuleId") String giftRuleId,
            @Param("publishStatus") String publishStatus,
            @Param("operator") String operator,
            @Param("now") OffsetDateTime now
    );

    int countExistingTicketProducts(@Param("productCodes") List<String> productCodes);

    List<TicketProductOptionRow> findTicketProductOptions(
            @Param("keyword") String keyword,
            @Param("limit") int limit
    );

    record ProductRow(
            String id,
            String spuId,
            String productCode,
            String title,
            String subtitle,
            String categoryIds,
            String brandName,
            String characterName,
            String merchantId,
            String merchantName,
            String productType,
            String businessScope,
            String linkedBizId,
            String linkedBizTitle,
            String linkedBizRuleText,
            String memberLevelCodes,
            Long pointsPrice,
            String shelfStatus,
            String healthFlags,
            String fulfillmentMethods,
            String tags,
            String salesText,
            int salesCount,
            long minPrice,
            long maxPrice,
            Long marketMinPrice,
            Long marketMaxPrice,
            String saleStatus,
            OffsetDateTime saleStartAt,
            OffsetDateTime saleEndAt,
            String mainImageUrl,
            String galleryImages,
            String detailImages,
            String detailHtml,
            String shareTitle,
            String shareImageUrl,
            String servicePhone,
            String paramGroups,
            int limitPerOrder,
            Integer limitPerMember,
            boolean canRefund,
            boolean canAfterSale,
            String afterSaleRule,
            String couponIds,
            String promotionText,
            String recommendProductIds,
            String specGroups,
            String skus,
            String shippingRule,
            String auditRecords,
            String ticketProductCodes,
            String ticketBundleRules,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record SkuRow(
            String id,
            String spuId,
            String skuId,
            String skuCode,
            String optionIds,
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
            OffsetDateTime preSaleShipAt,
            String warehouseId,
            String channel,
            String saleStatus,
            String productTitle,
            String shippingRule,
            String publishStatus,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record InventoryRow(
            String id,
            String inventoryId,
            String spuId,
            String skuId,
            String productTitle,
            String skuText,
            String warehouseId,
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
            String supportedRegionKeywords,
            String unsupportedRegionKeywords,
            String reasonText,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record CategoryRow(
            String id,
            String categoryId,
            String parentId,
            String title,
            String iconUrl,
            String bannerUrl,
            int sortOrder,
            int linkedProductCount,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record RecommendationRow(
            String id,
            String poolId,
            String title,
            String placement,
            String keyword,
            String sourceType,
            String sourceRefType,
            String sourceRefId,
            String sourceRefIds,
            String sourceRefLabel,
            String linkedProductIds,
            int sortOrder,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record GiftRuleRow(
            String id,
            String giftRuleId,
            String title,
            String conditionType,
            Long thresholdAmount,
            Integer thresholdQuantity,
            String applicableProductIds,
            String giftProductIds,
            String couponTemplateIds,
            int giftQuantity,
            int stockLimit,
            int issuedCount,
            int lockedCount,
            OffsetDateTime startAt,
            OffsetDateTime endAt,
            String publishStatus,
            String channels,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiredAt,
            String operator,
            OffsetDateTime updatedAt
    ) {
    }

    record TicketProductOptionRow(
            String productCode,
            String title,
            String productType,
            String publishStatus,
            long minPrice,
            long maxPrice,
            String channels,
            OffsetDateTime updatedAt
    ) {
    }
}
