package com.example.hellokitty.adminconfig.dto.ticket;

import java.util.List;
import java.util.Map;

import com.example.hellokitty.common.purchase.PackageItemDetailGroup;

/**
 * 管理后台票务商品完整视图。
 */
public record TicketProductView(
        String id,
        String productCode,
        int sortOrder,
        String title,
        String subtitle,
        String productType,
        String categorySection,
        String classifyName,
        String admissionMode,
        String capacityMode,
        String fulfillmentType,
        boolean realNameRequired,
        List<String> requiredFields,
        String travelerSlotMode,
        List<String> verificationMethods,
        List<String> entryMethods,
        String usageInstructionHtml,
        Map<String, Object> cardRule,
        List<ImageAsset> coverImages,
        List<String> tags,
        String badgeText,
        long minPrice,
        long maxPrice,
        String stockMode,
        String saleStartAt,
        String saleEndAt,
        String dailySaleStartTime,
        String dailySaleEndTime,
        String visitStartAt,
        String visitEndAt,
        List<String> blackoutDates,
        String entryTimeText,
        String entryAddress,
        String servicePhone,
        String notice,
        String refundRule,
        boolean offlineSaleEnabled,
        String offlineIssueMode,
        List<String> posTerminalScope,
        List<String> gateDeviceScope,
        List<String> verificationChannels,
        boolean idCardVerificationRequired,
        boolean memberCodeVerificationRequired,
        boolean manualFallbackEnabled,
        List<TicketAddon> addons,
        List<AuditRecord> auditRecords,
        List<SkuRule> skuRules,
        String publishStatus,
        List<String> channels,
        String effectiveAt,
        String expiredAt,
        String operator,
        String updatedAt,
        List<PackageItem> packageItems
) {
    public TicketProductView(
            String id,
            String productCode,
            int sortOrder,
            String title,
            String subtitle,
            String productType,
            String categorySection,
            String classifyName,
            String admissionMode,
            String capacityMode,
            String fulfillmentType,
            boolean realNameRequired,
            List<String> requiredFields,
            String travelerSlotMode,
            List<String> verificationMethods,
            List<String> entryMethods,
            String usageInstructionHtml,
            Map<String, Object> cardRule,
            List<ImageAsset> coverImages,
            List<String> tags,
            String badgeText,
            long minPrice,
            long maxPrice,
            String stockMode,
            String saleStartAt,
            String saleEndAt,
            String dailySaleStartTime,
            String dailySaleEndTime,
            String visitStartAt,
            String visitEndAt,
            List<String> blackoutDates,
            String entryTimeText,
            String entryAddress,
            String servicePhone,
            String notice,
            String refundRule,
            boolean offlineSaleEnabled,
            String offlineIssueMode,
            List<String> posTerminalScope,
            List<String> gateDeviceScope,
            List<String> verificationChannels,
            boolean idCardVerificationRequired,
            boolean memberCodeVerificationRequired,
            boolean manualFallbackEnabled,
            List<TicketAddon> addons,
            List<AuditRecord> auditRecords,
            List<SkuRule> skuRules,
            String publishStatus,
            List<String> channels,
            String effectiveAt,
            String expiredAt,
            String operator,
            String updatedAt
    ) {
        this(
                id, productCode, sortOrder, title, subtitle, productType, categorySection, classifyName, admissionMode,
                capacityMode, fulfillmentType, realNameRequired, requiredFields, travelerSlotMode, verificationMethods,
                entryMethods, usageInstructionHtml, cardRule, coverImages, tags, badgeText, minPrice, maxPrice, stockMode,
                saleStartAt, saleEndAt, dailySaleStartTime, dailySaleEndTime, visitStartAt, visitEndAt, blackoutDates,
                entryTimeText, entryAddress, servicePhone, notice, refundRule, offlineSaleEnabled, offlineIssueMode,
                posTerminalScope, gateDeviceScope, verificationChannels, idCardVerificationRequired,
                memberCodeVerificationRequired, manualFallbackEnabled, addons, auditRecords, skuRules, publishStatus,
                channels, effectiveAt, expiredAt, operator, updatedAt, List.of()
        );
    }

    public record ImageAsset(
            String id,
            String url,
            String alt,
            int sortOrder
    ) {
    }

    public record SkuRule(
            String id,
            String productId,
            String variantCode,
            String name,
            String audience,
            long basePrice,
            Long marketPrice,
            int minQuantity,
            int maxQuantity,
            String travelerSlotMode,
            List<String> travelerRoles,
            List<String> requiredFields,
            boolean mobileRequired,
            boolean certificateRequired,
            String qualificationRule,
            String verificationMethod,
            String zhiyoubaoGoodsCode,
            boolean offlineIdentityRequired,
            String refundRule,
            Integer packagePersonCount,
            String packageComposition,
            String dayMode
    ) {
    }

    public record PackageItem(
            String itemNo,
            String itemType,
            String itemTypeText,
            String itemName,
            int quantity,
            Long unitOriginalPriceCent,
            Long unitSettlePriceCent,
            String audienceText,
            String location,
            String description,
            List<String> includes,
            String bookingRule,
            String usageRule,
            String usageRuleNote,
            String fulfillmentType,
            String fulfillmentTypeText,
            String refProductCode,
            String couponTemplateId,
            Boolean gift,
            List<PackageItemDetailGroup> itemDetails
    ) {
        public PackageItem(
                String itemNo,
                String itemType,
                String itemTypeText,
                String itemName,
                int quantity,
                Long unitOriginalPriceCent,
                Long unitSettlePriceCent,
                String audienceText,
                String location,
                String description,
                List<String> includes,
                String bookingRule,
                String usageRule,
                String usageRuleNote,
                String fulfillmentType,
                String fulfillmentTypeText,
                String refProductCode,
                String couponTemplateId,
                Boolean gift
        ) {
            this(
                    itemNo,
                    itemType,
                    itemTypeText,
                    itemName,
                    quantity,
                    unitOriginalPriceCent,
                    unitSettlePriceCent,
                    audienceText,
                    location,
                    description,
                    includes,
                    bookingRule,
                    usageRule,
                    usageRuleNote,
                    fulfillmentType,
                    fulfillmentTypeText,
                    refProductCode,
                    couponTemplateId,
                    gift,
                    List.of()
            );
        }

        public PackageItem {
            includes = includes == null ? List.of() : List.copyOf(includes);
            itemDetails = itemDetails == null ? List.of() : List.copyOf(itemDetails);
        }
    }

    public record TicketAddon(
            String id,
            String addonType,
            String addonObjectId,
            String addonObjectName,
            int defaultQuantity,
            int minQuantity,
            int maxQuantity,
            boolean requiresBaseTicket,
            List<String> displayScenes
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
}
